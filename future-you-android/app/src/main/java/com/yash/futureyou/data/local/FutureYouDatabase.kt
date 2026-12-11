package com.yash.futureyou.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.yash.futureyou.data.local.converter.DateConverter
import com.yash.futureyou.data.local.converter.ListConverter
import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.data.local.dao.UserProfileDao
import com.yash.futureyou.data.local.entity.Recording
import com.yash.futureyou.data.local.entity.UserProfile

@Database(
    entities = [Recording::class, UserProfile::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(DateConverter::class, ListConverter::class)
abstract class FutureYouDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun userProfileDao(): UserProfileDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recordings_new` (
                        `id` TEXT NOT NULL,
                        `remoteId` TEXT,
                        `syncStatus` TEXT NOT NULL DEFAULT 'LOCAL_CAPTURED',
                        `uploadAttempts` INTEGER NOT NULL DEFAULT 0,
                        `lastError` TEXT,
                        `prompt` TEXT NOT NULL,
                        `promptCategory` TEXT NOT NULL DEFAULT 'general',
                        `audioPath` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `transcript` TEXT NOT NULL DEFAULT '',
                        `confidenceScore` INTEGER,
                        `clarityScore` INTEGER,
                        `pacingScore` INTEGER,
                        `fillerWordsScore` INTEGER,
                        `overallScore` INTEGER,
                        `energyScore` INTEGER,
                        `toneScore` INTEGER,
                        `structureScore` INTEGER,
                        `fillerWordsCount` INTEGER NOT NULL DEFAULT 0,
                        `wordsPerMinute` REAL NOT NULL DEFAULT 0,
                        `feedback` TEXT NOT NULL DEFAULT '',
                        `strengths` TEXT NOT NULL DEFAULT '',
                        `improvements` TEXT NOT NULL DEFAULT '',
                        `unavailableMetrics` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `recordings_new` (
                        `id`, `prompt`, `promptCategory`, `audioPath`, `durationSeconds`,
                        `transcript`, `confidenceScore`, `clarityScore`, `pacingScore`,
                        `fillerWordsScore`, `overallScore`, `fillerWordsCount`,
                        `wordsPerMinute`, `feedback`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`, `prompt`, `promptCategory`, `audioPath`, `durationSeconds`,
                        `transcript`,
                        CASE WHEN `overallScore` > 0 OR `transcript` != '' THEN `confidenceScore` ELSE NULL END,
                        CASE WHEN `overallScore` > 0 OR `transcript` != '' THEN `clarityScore` ELSE NULL END,
                        CASE WHEN `overallScore` > 0 OR `transcript` != '' THEN `pacingScore` ELSE NULL END,
                        CASE WHEN `overallScore` > 0 OR `transcript` != '' THEN `fillerWordsScore` ELSE NULL END,
                        CASE WHEN `overallScore` > 0 OR `transcript` != '' THEN `overallScore` ELSE NULL END,
                        `fillerWordsCount`, `wordsPerMinute`, `feedback`, `createdAt`, `updatedAt`
                    FROM `recordings`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `recordings`")
                db.execSQL("ALTER TABLE `recordings_new` RENAME TO `recordings`")
            }
        }

        @Volatile
        private var INSTANCE: FutureYouDatabase? = null

        fun getInstance(context: Context): FutureYouDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FutureYouDatabase::class.java,
                    "futureyou.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
