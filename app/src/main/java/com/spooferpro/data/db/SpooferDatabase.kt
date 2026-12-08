package com.spooferpro.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SavedLocationEntity::class, SpoofHistoryEntity::class, SpoofRoutineEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class SpooferDatabase : RoomDatabase() {
    abstract fun savedLocationDao(): SavedLocationDao

    abstract fun spoofHistoryDao(): SpoofHistoryDao

    abstract fun savedRoutineDao(): SavedRoutineDao
}
