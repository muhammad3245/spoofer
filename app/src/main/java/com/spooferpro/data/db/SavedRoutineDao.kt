package com.spooferpro.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedRoutineDao {
    @Query("SELECT * FROM saved_routines ORDER BY createdAt DESC")
    fun getAll(): Flow<List<SpoofRoutineEntity>>

    @Query("SELECT * FROM saved_routines WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SpoofRoutineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(routine: SpoofRoutineEntity): Long

    @Delete
    suspend fun delete(routine: SpoofRoutineEntity)
}
