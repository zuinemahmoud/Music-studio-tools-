package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        SnapshotEntity::class,
        AiMemoryEntity::class,
        ActivityLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MelodyLabDatabase : RoomDatabase() {
    abstract fun dao(): MelodyLabDao

    companion object {
        @Volatile
        private var instance: MelodyLabDatabase? = null

        fun getInstance(context: Context): MelodyLabDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MelodyLabDatabase::class.java,
                    "melody_lab_studio.db",
                ).build().also { instance = it }
            }
        }
    }
}
