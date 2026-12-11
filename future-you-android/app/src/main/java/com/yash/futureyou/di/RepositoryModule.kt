package com.yash.futureyou.di

import com.yash.futureyou.data.repository.RecordingRepositoryImpl
import com.yash.futureyou.data.repository.UserProfileRepositoryImpl
import com.yash.futureyou.domain.repository.RecordingRepository
import com.yash.futureyou.domain.repository.UserProfileRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideRecordingRepository(impl: RecordingRepositoryImpl): RecordingRepository = impl

    @Provides
    @Singleton
    fun provideUserProfileRepository(impl: UserProfileRepositoryImpl): UserProfileRepository = impl
}