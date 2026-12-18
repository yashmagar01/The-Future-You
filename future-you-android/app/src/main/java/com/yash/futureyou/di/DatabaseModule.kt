package com.yash.futureyou.di

import android.content.Context
import androidx.room.Room
import com.yash.futureyou.data.local.FutureYouDatabase
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.data.local.dao.UserProfileDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FutureYouDatabase {
        return Room.databaseBuilder(
            context,
            FutureYouDatabase::class.java,
            "futureyou.db"
        )
            .addMigrations(FutureYouDatabase.MIGRATION_1_2, FutureYouDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideRecordingDao(database: FutureYouDatabase): RecordingDao = database.recordingDao()

    @Provides
    fun provideUserProfileDao(database: FutureYouDatabase): UserProfileDao = database.userProfileDao()

    @Provides
    fun provideProgressDao(database: FutureYouDatabase): ProgressDao = database.progressDao()
}
