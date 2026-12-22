package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MelodyLabDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    @Query("SELECT * FROM project_snapshots WHERE projectId = :projectId ORDER BY timestampMs DESC LIMIT 40")
    fun observeSnapshots(projectId: String): Flow<List<SnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(entity: SnapshotEntity)

    @Query("DELETE FROM project_snapshots WHERE projectId = :projectId")
    suspend fun deleteSnapshotsForProject(projectId: String)

    @Query("SELECT * FROM ai_memory ORDER BY updatedAtMs DESC")
    fun observeMemories(): Flow<List<AiMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(entity: AiMemoryEntity)

    @Query("DELETE FROM ai_memory WHERE id = :id")
    suspend fun deleteMemory(id: String)

    @Query("DELETE FROM ai_memory")
    suspend fun clearAllMemories()

    @Query("SELECT * FROM ai_activity_logs ORDER BY timestampMs DESC LIMIT 50")
    fun observeActivities(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(entity: ActivityLogEntity)

    // V2 DAOs
    @Query("SELECT * FROM lyrics_entries ORDER BY updatedAtMs DESC")
    fun observeLyrics(): Flow<List<LyricsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: LyricsEntity)

    @Query("DELETE FROM lyrics_entries WHERE id = :id")
    suspend fun deleteLyrics(id: String)

    @Query("SELECT * FROM cover_designs ORDER BY updatedAtMs DESC")
    fun observeCovers(): Flow<List<CoverEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCover(entity: CoverEntity)

    @Query("DELETE FROM cover_designs WHERE id = :id")
    suspend fun deleteCover(id: String)

    @Query("SELECT * FROM ai_providers ORDER BY priority ASC, updatedAtMs DESC")
    fun observeProviders(): Flow<List<AiProviderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProvider(entity: AiProviderEntity)

    @Query("DELETE FROM ai_providers WHERE id = :id")
    suspend fun deleteProvider(id: String)

    @Query("SELECT * FROM drum_presets ORDER BY updatedAtMs DESC")
    fun observeDrumPresets(): Flow<List<DrumPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrumPreset(entity: DrumPresetEntity)

    @Query("DELETE FROM drum_presets WHERE id = :id")
    suspend fun deleteDrumPreset(id: String)

    // V2.2.2 Persistent Sample Library DAOs
    @Query("SELECT * FROM samples ORDER BY isFavorite DESC, updatedAtMs DESC")
    fun observeSamples(): Flow<List<SampleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSample(entity: SampleEntity)

    @Query("DELETE FROM samples WHERE id = :id")
    suspend fun deleteSample(id: String)
}
