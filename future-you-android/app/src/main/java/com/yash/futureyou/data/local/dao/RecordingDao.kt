package com.yash.futureyou.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.yash.futureyou.data.local.entity.Recording
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: Recording)

    @Update
    suspend fun update(recording: Recording)

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun getById(id: String): Flow<Recording?>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getByIdOnce(id: String): Recording?

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Recording>>

    @Query("SELECT * FROM recordings WHERE syncStatus IN (:statuses) ORDER BY createdAt ASC")
    suspend fun getBySyncStatuses(statuses: List<String>): List<Recording>

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC LIMIT :limit")
    fun getRecent(limit: Int): Flow<List<Recording>>

    @Query("SELECT COUNT(*) FROM recordings")
    suspend fun getCount(): Int

    @Query("SELECT SUM(durationSeconds) FROM recordings")
    suspend fun getTotalDuration(): Long?

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM recordings")
    suspend fun deleteAll()
}
