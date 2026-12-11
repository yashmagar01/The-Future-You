package com.yash.futureyou.data.repository

import com.yash.futureyou.data.local.dao.UserProfileDao
import com.yash.futureyou.data.local.entity.UserProfile as EntityUserProfile
import com.yash.futureyou.domain.model.UserProfile as DomainUserProfile
import com.yash.futureyou.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserProfileRepositoryImpl @Inject constructor(
    private val dao: UserProfileDao
) : UserProfileRepository {

    override suspend fun save(profile: DomainUserProfile) {
        dao.insert(profile.toEntity())
    }

    override fun getCurrent(): Flow<DomainUserProfile?> {
        return dao.getCurrent().map { it?.let { DomainUserProfile.fromEntity(it) } }
    }

    override suspend fun delete() {
        // Get current user ID and delete
        // For simplicity, we'll just delete the known ID
        dao.delete("current_user")
    }
}