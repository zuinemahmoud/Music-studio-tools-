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

// --- V2 Entities (MIGRATION_1_2) ---
@Entity(tableName = "lyrics_entries")
data class LyricsEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    val language: String,
    val payloadJson: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "cover_designs")
data class CoverEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    val style: String,
    val payloadJson: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "ai_providers")
data class AiProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val priority: Int,
    val enabled: Boolean,
    val payloadJson: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "drum_presets")
data class DrumPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val genre: String,
    val stepCount: Int,
    val payloadJson: String,
    val updatedAtMs: Long,
)

// --- V2.2.2 Entity (MIGRATION_2_3) ---
@Entity(tableName = "samples")
data class SampleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val uriString: String,
    val mimeType: String,
    val isFavorite: Boolean,
    val payloadJson: String,
    val updatedAtMs: Long,
)

