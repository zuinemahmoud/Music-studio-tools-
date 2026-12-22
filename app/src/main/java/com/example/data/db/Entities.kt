package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val genre: String,
    val bpm: Int,
    val keyLabel: String,
    val versionNumber: Int,
    val payloadJson: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "project_snapshots")
data class SnapshotEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val versionNumber: Int,
    val label: String,
    val reason: String,
    val sourceMode: String,
    val payloadJson: String,
    val timestampMs: Long,
)

@Entity(tableName = "ai_memory")
data class AiMemoryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val key: String,
    val value: String,
    val confidence: Float,
    val updatedAtMs: Long,
)

@Entity(tableName = "ai_activity_logs")
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val roleName: String,
    val title: String,
    val detail: String,
    val sourceLabel: String,
    val isWarning: Boolean,
    val timestampMs: Long,
)
