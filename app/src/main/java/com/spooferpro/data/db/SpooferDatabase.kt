package com.spooferpro.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SavedLocationEntity::class, SpoofHistoryEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class SpooferDatabase : RoomDatabase() {
    abstract fun savedLocationDao(): SavedLocationDao

    abstract fun spoofHistoryDao(): SpoofHistoryDao
}
