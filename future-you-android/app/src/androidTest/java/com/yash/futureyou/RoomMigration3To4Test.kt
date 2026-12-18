package com.yash.futureyou

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yash.futureyou.data.local.FutureYouDatabase
import com.yash.futureyou.data.local.entity.PendingPlayScoreEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Instrumented Room migration test exercising a genuine SQLite v3 fixture upgraded through
 * [FutureYouDatabase.MIGRATION_3_4] and validated by Room's schema verifier.
 */
@RunWith(AndroidJUnit4::class)
class RoomMigration3To4Test {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun v3DatabaseUpgradesToV4PreservingPendingAndBackfillingSynced() = runBlocking {
        val dbName = "room_mig_3_4_${UUID.randomUUID()}.db"
        try {
            val v3Helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `recordings` (
                                    `id` TEXT NOT NULL, `remoteId` TEXT, `syncStatus` TEXT NOT NULL,
                                    `uploadAttempts` INTEGER NOT NULL, `lastError` TEXT,
                                    `prompt` TEXT NOT NULL, `promptCategory` TEXT NOT NULL,
                                    `audioPath` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL,
                                    `transcript` TEXT NOT NULL, `confidenceScore` INTEGER,
                                    `clarityScore` INTEGER, `pacingScore` INTEGER,
                                    `fillerWordsScore` INTEGER, `overallScore` INTEGER,
                                    `energyScore` INTEGER, `toneScore` INTEGER,
                                    `structureScore` INTEGER, `fillerWordsCount` INTEGER NOT NULL,
                                    `wordsPerMinute` REAL NOT NULL, `feedback` TEXT NOT NULL,
                                    `strengths` TEXT NOT NULL, `improvements` TEXT NOT NULL,
                                    `unavailableMetrics` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                    `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `user_profiles` (
                                    `id` TEXT NOT NULL, `email` TEXT NOT NULL, `displayName` TEXT NOT NULL,
                                    `photoUrl` TEXT NOT NULL, `role` TEXT NOT NULL, `primaryGoal` TEXT NOT NULL,
                                    `selectedTopics` TEXT NOT NULL, `speakingStyle` TEXT NOT NULL,
                                    `comfortLevel` TEXT NOT NULL, `preferredLengthMinutes` INTEGER NOT NULL,
                                    `languages` TEXT NOT NULL, `hasCompletedOnboarding` INTEGER NOT NULL,
                                    `totalRecordings` INTEGER NOT NULL, `totalDurationSeconds` INTEGER NOT NULL,
                                    `currentStreak` INTEGER NOT NULL, `longestStreak` INTEGER NOT NULL,
                                    `lastRecordingDate` INTEGER, `createdAt` INTEGER NOT NULL,
                                    `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `learn_progress` (
                                    `userScope` TEXT NOT NULL, `lessonId` TEXT NOT NULL, `done` INTEGER NOT NULL,
                                    `stars` INTEGER NOT NULL, `xp` INTEGER NOT NULL,
                                    `currentCardIndex` INTEGER NOT NULL, `completedAt` TEXT,
                                    `updatedAtEpochMs` INTEGER NOT NULL, `pendingSync` INTEGER NOT NULL,
                                    PRIMARY KEY(`userScope`, `lessonId`)
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `play_level_progress` (
                                    `userScope` TEXT NOT NULL, `levelId` TEXT NOT NULL, `bestScore` INTEGER NOT NULL,
                                    `stars` INTEGER NOT NULL, `attempts` INTEGER NOT NULL, `status` TEXT NOT NULL,
                                    `completedAt` TEXT, `updatedAtEpochMs` INTEGER NOT NULL,
                                    `pendingSync` INTEGER NOT NULL, PRIMARY KEY(`userScope`, `levelId`)
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `play_user_state` (
                                    `userScope` TEXT NOT NULL, `xp` INTEGER NOT NULL, `legacyBaseXp` INTEGER NOT NULL,
                                    `xpEventsJson` TEXT NOT NULL, `badgesJson` TEXT NOT NULL,
                                    `badgeDatesJson` TEXT NOT NULL, `streak` INTEGER NOT NULL,
                                    `longestStreak` INTEGER NOT NULL, `lastActiveDate` TEXT,
                                    `claimedSessionsJson` TEXT NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL,
                                    `pendingSync` INTEGER NOT NULL, PRIMARY KEY(`userScope`)
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `pending_play_score_sync` (
                                    `sessionId` TEXT NOT NULL, `userScope` TEXT NOT NULL, `levelId` TEXT NOT NULL,
                                    `levelNumber` INTEGER NOT NULL, `score` INTEGER NOT NULL, `stars` INTEGER NOT NULL,
                                    `xp` INTEGER NOT NULL, `displayName` TEXT, `attempts` INTEGER NOT NULL,
                                    `lastError` TEXT, `createdAtEpochMs` INTEGER NOT NULL, `synced` INTEGER NOT NULL,
                                    PRIMARY KEY(`sessionId`)
                                )
                                """.trimIndent()
                            )

                            db.execSQL("INSERT INTO learn_progress VALUES ('user-a','learn-1',1,3,25,0,'2026-12-18T10:00:00Z',1735689600000,0)")
                            db.execSQL("INSERT INTO play_user_state VALUES ('user-a',120,40,'{\"sess-synced-1\":80}','[]','{}',2,2,'2026-12-18','[\"sess-synced-1\"]',1735689600000,0)")
                            db.execSQL("INSERT INTO pending_play_score_sync VALUES ('sess-pending-a','user-a','level-calm-grounded',1,85,3,40,'Alice',2,'Timeout',1735689600000,0)")
                            db.execSQL("INSERT INTO pending_play_score_sync VALUES ('sess-synced-a','user-a','level-build-confidence',2,88,3,45,'Alice',1,NULL,1735689601000,1)")
                            db.execSQL("INSERT INTO pending_play_score_sync VALUES ('sess-pending-b','user-b','level-calm-grounded',1,75,2,40,'Bob',0,NULL,1735689602000,0)")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            v3Helper.writableDatabase.close()
            v3Helper.close()

            val migratedDb = FutureYouDatabase.buildDatabase(context, dbName)
            try {
                val dao = migratedDb.progressDao()

                val learnRows = dao.getLearnProgressOnce("user-a")
                assertEquals(1, learnRows.size)
                assertTrue(learnRows.single().done)

                val userState = dao.getPlayUserStateOnce("user-a")
                assertNotNull(userState)
                assertEquals(120, userState!!.xp)

                val pendingA = dao.getPendingScores("user-a")
                assertEquals(1, pendingA.size)
                assertEquals("sess-pending-a", pendingA.single().sessionId)
                assertEquals(PendingPlayScoreEntity.SYNC_STATE_PENDING, pendingA.single().syncState)
                assertFalse(pendingA.single().synced)

                // Quarantined conflict row remains isolated to user-a and excluded from user-b pending
                dao.updatePendingScore(
                    pendingA.single().copy(
                        syncState = PendingPlayScoreEntity.SYNC_STATE_CONFLICT_FAILED,
                        lastError = "Conflict (409)"
                    )
                )
                assertEquals(0, dao.getPendingScores("user-a").size)
                assertEquals(1, dao.getConflictScores("user-a").size)
                assertEquals(1, dao.getPendingScores("user-b").size)
                assertEquals(0, dao.getConflictScores("user-b").size)
            } finally {
                migratedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
