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
import com.yash.futureyou.data.local.dao.ProgressDao
import com.yash.futureyou.data.local.dao.RecordingDao
import com.yash.futureyou.data.local.dao.UserProfileDao
import com.yash.futureyou.data.local.entity.DailyActivityEntity
import com.yash.futureyou.data.local.entity.LearnProgressEntity
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import com.yash.futureyou.data.local.entity.PlayLevelProgressEntity
import com.yash.futureyou.data.local.entity.PlayUserStateEntity
import com.yash.futureyou.data.local.entity.Recording
import com.yash.futureyou.data.local.entity.UserProfile
import com.yash.futureyou.data.play.PlayLevelsData

@Database(
    entities = [
        Recording::class,
        UserProfile::class,
        LearnProgressEntity::class,
        PlayLevelProgressEntity::class,
        PlayUserStateEntity::class,
        PendingPlayScoreEntity::class,
        DailyActivityEntity::class
    ],
    version = 7,
    exportSchema = false
)
@TypeConverters(DateConverter::class, ListConverter::class)
abstract class FutureYouDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun progressDao(): ProgressDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learn_progress` (
                        `userScope` TEXT NOT NULL,
                        `lessonId` TEXT NOT NULL,
                        `done` INTEGER NOT NULL,
                        `stars` INTEGER NOT NULL,
                        `xp` INTEGER NOT NULL,
                        `currentCardIndex` INTEGER NOT NULL,
                        `completedAt` TEXT,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        PRIMARY KEY(`userScope`, `lessonId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `play_level_progress` (
                        `userScope` TEXT NOT NULL,
                        `levelId` TEXT NOT NULL,
                        `bestScore` INTEGER NOT NULL,
                        `stars` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `completedAt` TEXT,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        PRIMARY KEY(`userScope`, `levelId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `play_user_state` (
                        `userScope` TEXT NOT NULL,
                        `xp` INTEGER NOT NULL,
                        `legacyBaseXp` INTEGER NOT NULL,
                        `xpEventsJson` TEXT NOT NULL,
                        `badgesJson` TEXT NOT NULL,
                        `badgeDatesJson` TEXT NOT NULL,
                        `streak` INTEGER NOT NULL,
                        `longestStreak` INTEGER NOT NULL,
                        `lastActiveDate` TEXT,
                        `claimedSessionsJson` TEXT NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `pendingSync` INTEGER NOT NULL,
                        PRIMARY KEY(`userScope`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_play_score_sync` (
                        `sessionId` TEXT NOT NULL,
                        `userScope` TEXT NOT NULL,
                        `levelId` TEXT NOT NULL,
                        `levelNumber` INTEGER NOT NULL,
                        `score` INTEGER NOT NULL,
                        `stars` INTEGER NOT NULL,
                        `xp` INTEGER NOT NULL,
                        `displayName` TEXT,
                        `attempts` INTEGER NOT NULL,
                        `lastError` TEXT,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `synced` INTEGER NOT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pending_play_score_sync` ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'PENDING'"
                )
                db.execSQL(
                    "UPDATE `pending_play_score_sync` SET `syncState` = 'SYNCED' WHERE `synced` = 1"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `userScope` TEXT NOT NULL DEFAULT 'local'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `publicMediaUri` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `publicExportFileName` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `mimeType` TEXT NOT NULL DEFAULT 'audio/mp4'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `fileSizeBytes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `mediaValidationState` TEXT NOT NULL DEFAULT 'SAVED_PRIVATE'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `publicExportState` TEXT NOT NULL DEFAULT 'NOT_APPLICABLE'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `processingState` TEXT NOT NULL DEFAULT 'NOT_SUBMITTED'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `uploadProgressPercent` INTEGER")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `stutterCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `analysisVersion` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `analysisJson` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `serverErrorCode` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `notifiedAt` INTEGER")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `lastNotifiedEvent` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `isVideo` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `videoWidth` INTEGER")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `videoHeight` INTEGER")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `hasAudioTrack` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `hasVideoTrack` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `lastSyncAt` INTEGER")

                db.execSQL(
                    """
                    UPDATE `recordings`
                    SET `syncStatus` = 'COMPLETED',
                        `processingState` = 'COMPLETED'
                    WHERE `overallScore` IS NOT NULL
                      AND `overallScore` > 0
                      AND `syncStatus` = 'LOCAL_CAPTURED'
                    """.trimIndent()
                )

                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recordings_userScope_createdAt` ON `recordings` (`userScope`, `createdAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recordings_syncStatus_createdAt` ON `recordings` (`syncStatus`, `createdAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recordings_publicExportState` ON `recordings` (`publicExportState`)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `importSource` TEXT NOT NULL DEFAULT 'CAPTURED'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `sourceUri` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `videoCodec` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `audioCodec` TEXT")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `frameRate` REAL")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `audioSampleRateHz` INTEGER")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `audioChannelCount` INTEGER")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `audioPeakDbfs` REAL")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `audioRmsDbfs` REAL")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `audioSignalStatus` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `recordings` ADD COLUMN `mediaVerifiedAt` INTEGER")

                db.execSQL(
                    """
                    UPDATE `recordings`
                    SET `audioSignalStatus` = CASE
                        WHEN `hasAudioTrack` = 0 THEN 'NO_AUDIO_TRACK'
                        ELSE 'UNKNOWN'
                    END
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_activity` (
                        `userScope` TEXT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `xpEarned` INTEGER NOT NULL,
                        `levelsCompleted` INTEGER NOT NULL,
                        `practiceMinutes` INTEGER NOT NULL,
                        `practiceSessions` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`userScope`, `epochDay`)
                    )
                    """.trimIndent()
                )

                // Non-destructive backfill from real timestamped rows already stored on device:
                // recordings (practice minutes/sessions), completed Play levels (canonical base XP +
                // level completions), and completed Learn lessons (recorded lesson XP/sessions).
                // Dates are grouped by the device's local calendar day (epochDay = days since 1970-01-01).
                val levelXpCase = PlayLevelsData.allLevels.joinToString(separator = " ") { level ->
                    "WHEN '${level.id.replace("'", "''")}' THEN ${level.xpReward}"
                }.ifBlank { "WHEN '' THEN 0" }

                db.execSQL(
                    """
                    INSERT INTO `daily_activity` (
                        `userScope`, `epochDay`, `xpEarned`, `levelsCompleted`,
                        `practiceMinutes`, `practiceSessions`, `updatedAtEpochMs`
                    )
                    SELECT
                        userScope,
                        epochDay,
                        SUM(xpDelta),
                        SUM(levelsDelta),
                        SUM(minutesDelta),
                        SUM(sessionsDelta),
                        MAX(updatedAt)
                    FROM (
                        SELECT
                            `userScope` AS userScope,
                            CAST(julianday(date(`createdAt` / 1000, 'unixepoch', 'localtime')) - julianday('1970-01-01') AS INTEGER) AS epochDay,
                            0 AS xpDelta,
                            0 AS levelsDelta,
                            CAST((`durationSeconds` + 59) / 60 AS INTEGER) AS minutesDelta,
                            1 AS sessionsDelta,
                            `updatedAt` AS updatedAt
                        FROM `recordings`
                        UNION ALL
                        SELECT
                            `userScope`,
                            CAST(julianday(COALESCE(
                                date(substr(`completedAt`, 1, 19) || 'Z', 'localtime'),
                                date(`updatedAtEpochMs` / 1000, 'unixepoch', 'localtime')
                            )) - julianday('1970-01-01') AS INTEGER),
                            CASE `levelId` $levelXpCase ELSE 0 END,
                            1,
                            0,
                            1,
                            `updatedAtEpochMs`
                        FROM `play_level_progress`
                        WHERE `status` = 'completed'
                        UNION ALL
                        SELECT
                            `userScope`,
                            CAST(julianday(COALESCE(
                                date(substr(`completedAt`, 1, 19) || 'Z', 'localtime'),
                                date(`updatedAtEpochMs` / 1000, 'unixepoch', 'localtime')
                            )) - julianday('1970-01-01') AS INTEGER),
                            CASE WHEN `xp` > 0 THEN `xp` ELSE 0 END,
                            0,
                            0,
                            1,
                            `updatedAtEpochMs`
                        FROM `learn_progress`
                        WHERE `done` = 1
                    )
                    GROUP BY userScope, epochDay
                    HAVING epochDay IS NOT NULL
                    """.trimIndent()
                )
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7
        )

        @Volatile
        private var INSTANCE: FutureYouDatabase? = null

        internal fun buildDatabase(context: Context, dbName: String): FutureYouDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FutureYouDatabase::class.java,
                dbName
            )
                .addMigrations(*ALL_MIGRATIONS)
                .build()

        fun getInstance(context: Context): FutureYouDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context, "futureyou.db")
                    .also { INSTANCE = it }
            }
        }
    }
}
