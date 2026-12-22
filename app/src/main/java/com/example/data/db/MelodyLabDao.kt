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

    @Query("SELECT * FROM project_snapshots WHERE projectId = :projectId ORDER BY timestampMs DESC LIMIT 30")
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

    @Query("SELECT * FROM ai_activity_logs ORDER BY timestampMs DESC LIMIT 40")
    fun observeActivities(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(entity: ActivityLogEntity)
}
