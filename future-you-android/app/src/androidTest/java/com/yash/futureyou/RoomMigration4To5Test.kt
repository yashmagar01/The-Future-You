package com.yash.futureyou

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yash.futureyou.data.local.FutureYouDatabase
import com.yash.futureyou.domain.model.ProcessingState
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Instrumented Room migration test exercising a genuine SQLite v4 fixture upgraded through
 * [FutureYouDatabase.buildDatabase] and [FutureYouDatabase.MIGRATION_4_5], validated by
 * Room's schema verifier including columns and auto-named indices.
 */
@RunWith(AndroidJUnit4::class)
class RoomMigration4To5Test {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun v4DatabaseUpgradesToV5PreservingRowsPromotingLegacyAndCreatingIndices() = runBlocking {
        val dbName = "room_mig_4_5_${UUID.randomUUID()}.db"
        try {
            val v4Helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(4) {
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
                                    `syncState` TEXT NOT NULL, PRIMARY KEY(`sessionId`)
                                )
                                """.trimIndent()
                            )

                            db.execSQL(
                                """
                                INSERT INTO recordings VALUES (
                                    'legacy-scored', NULL, 'LOCAL_CAPTURED', 0, NULL,
                                    'Scored prompt', 'general', '/a.m4a', 20,
                                    'Great talk', 80, 82, 79, NULL, 82, 78, 80, 81, 1, 130.0,
                                    'Solid delivery', '["Clear"]', '["Pause"]', '[]', 1735689600000, 1735689600000
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO recordings VALUES (
                                    'legacy-draft', NULL, 'LOCAL_CAPTURED', 0, NULL,
                                    'Draft prompt', 'general', '/b.m4a', 10,
                                    '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, 0.0,
                                    '', '[]', '[]', '[]', 1735689601000, 1735689601000
                                )
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            v4Helper.writableDatabase.close()
            v4Helper.close()

            val migratedDb = FutureYouDatabase.buildDatabase(context, dbName)
            try {
                val dao = migratedDb.recordingDao()
                val scored = dao.getByIdOnce("legacy-scored")
                assertNotNull(scored)
                assertEquals(SyncStatus.COMPLETED, scored!!.syncStatus)
                assertEquals(ProcessingState.COMPLETED.name, scored.processingState)
                assertEquals(Recording.LOCAL_SCOPE, scored.userScope)
                assertEquals(PublicExportState.NOT_APPLICABLE.name, scored.publicExportState)
                assertTrue(scored.hasAudioTrack)
                assertEquals(false, scored.isVideo)

                val draft = dao.getByIdOnce("legacy-draft")
                assertNotNull(draft)
                assertEquals(SyncStatus.LOCAL_CAPTURED, draft!!.syncStatus)
                assertEquals(ProcessingState.NOT_SUBMITTED.name, draft.processingState)

                val indices = mutableSetOf<String>()
                migratedDb.openHelper.readableDatabase.query("PRAGMA index_list(recordings)").use { cursor ->
                    while (cursor.moveToNext()) {
                        indices += cursor.getString(cursor.getColumnIndexOrThrow("name"))
                    }
                }
                assertTrue(indices.contains("index_recordings_userScope_createdAt"))
                assertTrue(indices.contains("index_recordings_syncStatus_createdAt"))
                assertTrue(indices.contains("index_recordings_publicExportState"))

                // Atomic updateIfExists must NOT resurrect deleted row
                dao.delete("legacy-draft")
                assertEquals(0, dao.updateIfExists(draft.copy(syncStatus = SyncStatus.UPLOADING)))
                assertNull(dao.getByIdOnce("legacy-draft"))

                // Notification dedup claim works once
                assertEquals(1, dao.markNotifiedIfChanged("legacy-scored", "RESULTS_READY", 1735689609000L))
                assertEquals(0, dao.markNotifiedIfChanged("legacy-scored", "RESULTS_READY", 1735689610000L))

                // Scope reassignment
                assertEquals(1, dao.reassignLocalScopeToUser("user-1", 1735689611000L))
                assertEquals(1, dao.getAllForScope("user-1").first().size)
                assertEquals(0, dao.getAllForScope(Recording.LOCAL_SCOPE).first().size)
            } finally {
                migratedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
