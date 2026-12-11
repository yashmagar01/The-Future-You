package com.yash.futureyou.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.yash.futureyou.data.local.converter.DateConverter
import com.yash.futureyou.data.local.converter.ListConverter
import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.data.local.dao.UserProfileDao
import com.yash.futureyou.data.local.entity.Recording
import com.yash.futureyou.data.local.entity.UserProfile

@Database(
    entities = [Recording::class, UserProfile::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(DateConverter::class, ListConverter::class)
abstract class FutureYouDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun userProfileDao(): UserProfileDao

    companion object {
        @Volatile
        private var INSTANCE: FutureYouDatabase? = null

        fun getInstance(context: Context): FutureYouDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FutureYouDatabase::class.java,
                    "futureyou.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}