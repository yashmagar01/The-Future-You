package com.yash.futureyou.domain.repository

import com.yash.futureyou.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserProfileRepository {
    suspend fun save(profile: UserProfile)
    fun getCurrent(): Flow<UserProfile?>
    suspend fun delete()
}