package com.yash.futureyou.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.yash.futureyou.data.local.entity.UserProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: UserProfile)

    @Update
    suspend fun update(profile: UserProfile)

    @Query("SELECT * FROM user_profiles WHERE id = :id")
    fun getById(id: String): Flow<UserProfile?>

    @Query("SELECT * FROM user_profiles LIMIT 1")
    fun getCurrent(): Flow<UserProfile?>

    @Query("DELETE FROM user_profiles WHERE id = :id")
    suspend fun delete(id: String)
}