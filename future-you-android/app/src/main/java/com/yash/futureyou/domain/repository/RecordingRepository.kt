package com.yash.futureyou.domain.repository

import com.yash.futureyou.domain.model.Recording
import kotlinx.coroutines.flow.Flow

interface RecordingRepository {
    suspend fun save(recording: Recording)
    fun getById(id: String): Flow<Recording?>
    suspend fun getByIdOnce(id: String): Recording?
    suspend fun getBySyncStatuses(statuses: List<String>): List<Recording>
    fun getAll(): Flow<List<Recording>>
    fun getRecent(limit: Int): Flow<List<Recording>>
    suspend fun getCount(): Int
    suspend fun getTotalDuration(): Long
    suspend fun delete(id: String)
    suspend fun deleteAll()
}