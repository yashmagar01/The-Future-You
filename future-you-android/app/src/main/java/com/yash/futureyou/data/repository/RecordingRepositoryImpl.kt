package com.yash.futureyou.data.repository

import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.data.local.entity.Recording
import com.yash.futureyou.domain.model.Recording as DomainRecording
import com.yash.futureyou.domain.repository.RecordingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingRepositoryImpl @Inject constructor(
    private val dao: RecordingDao
) : RecordingRepository {

    override suspend fun save(recording: DomainRecording) {
        dao.insert(recording.toEntity())
    }

    override fun getById(id: String): Flow<DomainRecording?> {
        return dao.getById(id).map { it?.let { DomainRecording.fromEntity(it) } }
    }

    override suspend fun getByIdOnce(id: String): DomainRecording? {
        return dao.getByIdOnce(id)?.let { DomainRecording.fromEntity(it) }
    }

    override suspend fun getBySyncStatuses(statuses: List<String>): List<DomainRecording> {
        return dao.getBySyncStatuses(statuses).map { DomainRecording.fromEntity(it) }
    }

    override fun getAll(): Flow<List<DomainRecording>> {
        return dao.getAll().map { it.map { DomainRecording.fromEntity(it) } }
    }

    override fun getRecent(limit: Int): Flow<List<DomainRecording>> {
        return dao.getRecent(limit).map { it.map { DomainRecording.fromEntity(it) } }
    }

    override suspend fun getCount(): Int {
        return dao.getCount()
    }

    override suspend fun getTotalDuration(): Long {
        return dao.getTotalDuration() ?: 0L
    }

    override suspend fun delete(id: String) {
        dao.delete(id)
    }

    override suspend fun deleteAll() {
        dao.deleteAll()
    }
}