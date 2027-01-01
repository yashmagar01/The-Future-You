package com.yash.futureyou

import androidx.sqlite.db.SupportSQLiteDatabase
import com.yash.futureyou.data.local.FutureYouDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

/**
 * Local JVM Room SQLite migration verification executing the actual SQL emitted by
 * [FutureYouDatabase.MIGRATION_1_2] through [FutureYouDatabase.MIGRATION_6_7]
 * against a real SQLite 3.x database fixture.
 */
class RoomMigrationUnitTest {

    private fun captureMigrationSql(runMigration: (SupportSQLiteDatabase) -> Unit): List<String> {
        val statements = mutableListOf<String>()
        val proxyDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    if (args != null && args.isNotEmpty() && args[0] is String) {
                        statements.add(args[0] as String)
                    }
                    null
                }
                "isOpen" -> true
                "inTransaction" -> false
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    else -> null
                }
            }
        } as SupportSQLiteDatabase
        runMigration(proxyDb)
        return statements
    }

    @Test
    fun v1ThroughV7MigratesInRealSqlitePreservingRowsPromotingLegacyAndBackfillingDailyActivity() {
        val m12Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_1_2.migrate(it) }
        val m23Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_2_3.migrate(it) }
        val m34Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_3_4.migrate(it) }
        val m45Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_4_5.migrate(it) }
        val m56Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_5_6.migrate(it) }
        val m67Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_6_7.migrate(it) }

        assertTrue(m34Sql.any { it.contains("ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'PENDING'") })
        assertTrue(m34Sql.any { it.contains("SET `syncState` = 'SYNCED' WHERE `synced` = 1") })
        assertTrue(m45Sql.any { it.contains("ADD COLUMN `userScope` TEXT NOT NULL DEFAULT 'local'") })
        assertTrue(m45Sql.any { it.contains("index_recordings_userScope_createdAt") })
        assertTrue(m45Sql.any { it.contains("index_recordings_syncStatus_createdAt") })
        assertTrue(m45Sql.any { it.contains("index_recordings_publicExportState") })
        assertTrue(m56Sql.any { it.contains("ADD COLUMN `importSource`") })
        assertTrue(m56Sql.any { it.contains("ADD COLUMN `audioSignalStatus`") })
        assertTrue(m67Sql.any { it.contains("CREATE TABLE IF NOT EXISTS `daily_activity`") })
        assertTrue(m67Sql.any { it.contains("PRIMARY KEY(`userScope`, `epochDay`)") })
        assertTrue(m67Sql.any { it.contains("INSERT INTO `daily_activity`") })
        assertTrue(m67Sql.any { it.contains("GROUP BY userScope, epochDay") })

        val script = buildString {
            appendLine("import json, sqlite3")
            appendLine("conn = sqlite3.connect(':memory:')")
            appendLine("cur = conn.cursor()")
            appendLine("# Create v1 legacy recordings + user_profiles tables")
            appendLine("cur.execute('''CREATE TABLE recordings (id TEXT NOT NULL PRIMARY KEY, prompt TEXT NOT NULL, promptCategory TEXT NOT NULL, audioPath TEXT NOT NULL, durationSeconds INTEGER NOT NULL, transcript TEXT NOT NULL, confidenceScore INTEGER NOT NULL, clarityScore INTEGER NOT NULL, pacingScore INTEGER NOT NULL, fillerWordsScore INTEGER NOT NULL, overallScore INTEGER NOT NULL, fillerWordsCount INTEGER NOT NULL, wordsPerMinute REAL NOT NULL, feedback TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)''')")
            appendLine("cur.execute('''CREATE TABLE user_profiles (id TEXT NOT NULL PRIMARY KEY, email TEXT NOT NULL, displayName TEXT NOT NULL, photoUrl TEXT NOT NULL, role TEXT NOT NULL, primaryGoal TEXT NOT NULL, selectedTopics TEXT NOT NULL, speakingStyle TEXT NOT NULL, comfortLevel TEXT NOT NULL, preferredLengthMinutes INTEGER NOT NULL, languages TEXT NOT NULL, hasCompletedOnboarding INTEGER NOT NULL, totalRecordings INTEGER NOT NULL, totalDurationSeconds INTEGER NOT NULL, currentStreak INTEGER NOT NULL, longestStreak INTEGER NOT NULL, lastRecordingDate INTEGER, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)''')")
            appendLine("cur.execute(\"INSERT INTO recordings VALUES ('rec-v1','Tell me about yourself','general','/a.m4a',30,'hi',80,81,82,83,84,0,120.0,'good',1700000000000,1700000000000)\")")
            appendLine("cur.execute(\"INSERT INTO recordings VALUES ('rec-unanalyzed','Draft take','general','/b.m4a',12,'',0,0,0,0,0,0,0.0,'pending',1700000001000,1700000001000)\")")
            appendLine("cur.execute(\"INSERT INTO user_profiles VALUES ('current_user','a@example.com','Alice','','','','[]','','',2,'[]',1,1,30,2,3,1700000000000,1700000000000,1700000000000)\")")
            appendLine("for stmt in m12_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("for stmt in m23_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("cur.execute(\"INSERT INTO learn_progress VALUES ('user-a','learn-1',1,3,25,0,'2026-12-18T10:00:00Z',1735689600000,0)\")")
            appendLine("cur.execute(\"INSERT INTO play_level_progress VALUES ('user-a','level-calm-grounded',85,3,1,'completed','2026-12-18T10:05:00Z',1735689601000,0)\")")
            appendLine("cur.execute(\"INSERT INTO play_user_state VALUES ('user-a',120,40,'{}','[]','{}',2,2,'2026-12-18','[]',1735689601000,0)\")")
            appendLine("cur.execute(\"INSERT INTO pending_play_score_sync VALUES ('sess-pending-a','user-a','level-calm-grounded',1,85,3,40,'Alice',2,'Timeout',1735689600000,0)\")")
            appendLine("cur.execute(\"INSERT INTO pending_play_score_sync VALUES ('sess-synced-a','user-a','level-build-confidence',2,88,3,45,'Alice',1,NULL,1735689601000,1)\")")
            appendLine("cur.execute(\"INSERT INTO pending_play_score_sync VALUES ('sess-pending-b','user-b','level-calm-grounded',1,75,2,40,'Bob',0,NULL,1735689602000,0)\")")
            appendLine("for stmt in m34_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("for stmt in m45_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("for stmt in m56_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("for stmt in m67_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("import datetime as _dt")
            appendLine("def _epoch_day(d):")
            appendLine("    return (d - _dt.date(1970, 1, 1)).days")
            appendLine("def _ed_ts(ts_sec):")
            appendLine("    return _epoch_day(_dt.datetime.fromtimestamp(ts_sec).date())")
            appendLine("def _ed_iso_z(s):")
            appendLine("    return _epoch_day(_dt.datetime.strptime(s, '%Y-%m-%dT%H:%M:%SZ').replace(tzinfo=_dt.timezone.utc).astimezone().date())")
            appendLine("expected = {}")
            appendLine("def _add(scope, ed, xp, lv, mins, sess, upd):")
            appendLine("    k = (scope, ed)")
            appendLine("    old = expected.get(k, [0, 0, 0, 0, 0])")
            appendLine("    expected[k] = [old[0] + xp, old[1] + lv, old[2] + mins, old[3] + sess, max(old[4], upd)]")
            appendLine("_add('local', _ed_ts(1700000000), 0, 0, 1, 1, 1700000000000)")
            appendLine("_add('local', _ed_ts(1700000001), 0, 0, 1, 1, 1700000001000)")
            appendLine("_add('user-a', _ed_iso_z('2026-12-18T10:05:00Z'), 40, 1, 0, 1, 1735689601000)")
            appendLine("_add('user-a', _ed_iso_z('2026-12-18T10:00:00Z'), 25, 0, 0, 1, 1735689600000)")
            appendLine("daily_info = [r for r in cur.execute('PRAGMA table_info(daily_activity)').fetchall()]")
            appendLine("daily_cols = [(r[1], r[2], r[3], r[5]) for r in daily_info]")
            appendLine("daily_rows = cur.execute('SELECT userScope, epochDay, xpEarned, levelsCompleted, practiceMinutes, practiceSessions, updatedAtEpochMs FROM daily_activity ORDER BY userScope, epochDay').fetchall()")
            appendLine("actual = {(r[0], r[1]): [r[2], r[3], r[4], r[5], r[6]] for r in daily_rows}")
            appendLine("daily = {'daily_ok': actual == expected, 'daily_row_count': len(daily_rows), 'daily_total_xp': sum(r[2] for r in daily_rows), 'daily_total_levels': sum(r[3] for r in daily_rows), 'daily_total_minutes': sum(r[4] for r in daily_rows), 'daily_total_sessions': sum(r[5] for r in daily_rows), 'daily_cols': daily_cols, 'daily_actual': sorted([list(k) + v for k, v in actual.items()]), 'daily_expected': sorted([list(k) + v for k, v in expected.items()])}")
            appendLine("rec_cols = [r[1] for r in cur.execute('PRAGMA table_info(recordings)').fetchall()]")
            appendLine("rec_col_map = {r[1]: {'type': r[2], 'notnull': r[3], 'dflt': r[4]} for r in cur.execute('PRAGMA table_info(recordings)').fetchall()}")
            appendLine("rec_indices = sorted([r[1] for r in cur.execute('PRAGMA index_list(recordings)').fetchall()])")
            appendLine("cur.row_factory = sqlite3.Row")
            appendLine("recs = {r['id']: dict(r) for r in cur.execute('SELECT * FROM recordings').fetchall()}")
            appendLine("cols = [r[1] for r in cur.execute('PRAGMA table_info(pending_play_score_sync)').fetchall()]")
            appendLine("rows = {r[0]: {'userScope': r[1], 'synced': r[11], 'syncState': r[12], 'attempts': r[8], 'score': r[4]} for r in cur.execute('SELECT * FROM pending_play_score_sync').fetchall()}")
            appendLine("cur.execute(\"UPDATE pending_play_score_sync SET syncState = 'CONFLICT_FAILED', lastError = 'Conflict (409)' WHERE sessionId = 'sess-pending-a'\")")
            appendLine("pending_a = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-a' AND synced = 0 AND syncState = 'PENDING'\").fetchall()]")
            appendLine("conflict_a = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-a' AND synced = 0 AND syncState = 'CONFLICT_FAILED'\").fetchall()]")
            appendLine("pending_b = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-b' AND synced = 0 AND syncState = 'PENDING'\").fetchall()]")
            appendLine("conflict_b = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-b' AND synced = 0 AND syncState = 'CONFLICT_FAILED'\").fetchall()]")
            appendLine("counts = {'rec': cur.execute('SELECT COUNT(*) FROM recordings').fetchone()[0], 'prof': cur.execute('SELECT COUNT(*) FROM user_profiles').fetchone()[0], 'learn': cur.execute('SELECT COUNT(*) FROM learn_progress').fetchone()[0], 'play': cur.execute('SELECT COUNT(*) FROM play_level_progress').fetchone()[0], 'state': cur.execute('SELECT COUNT(*) FROM play_user_state').fetchone()[0]}")
            appendLine("print(json.dumps({'rec_col_count': len(rec_cols), 'rec_col_map': rec_col_map, 'rec_indices': rec_indices, 'recs': {'rec-v1': {'syncStatus': recs['rec-v1']['syncStatus'], 'processingState': recs['rec-v1']['processingState'], 'userScope': recs['rec-v1']['userScope'], 'mimeType': recs['rec-v1']['mimeType'], 'hasAudioTrack': recs['rec-v1']['hasAudioTrack'], 'isVideo': recs['rec-v1']['isVideo'], 'publicExportState': recs['rec-v1']['publicExportState'], 'mediaValidationState': recs['rec-v1']['mediaValidationState']}, 'rec-unanalyzed': {'syncStatus': recs['rec-unanalyzed']['syncStatus'], 'processingState': recs['rec-unanalyzed']['processingState']}}, 'cols': cols, 'rows': rows, 'pending_a': pending_a, 'conflict_a': conflict_a, 'pending_b': pending_b, 'conflict_b': conflict_b, 'counts': counts, 'daily': daily, 'daily_cols': daily_cols}))")
        }

        val payloadJson = buildString {
            fun quoteList(items: List<String>) = items.joinToString(
                prefix = "[",
                postfix = "]",
                separator = ","
            ) { s -> "\"\"\"" + s.replace("\\", "\\\\").replace("\"\"\"", "\\\"\\\"\\\"") + "\"\"\"" }
            appendLine("m12_sql = ${quoteList(m12Sql)}")
            appendLine("m23_sql = ${quoteList(m23Sql)}")
            appendLine("m34_sql = ${quoteList(m34Sql)}")
            appendLine("m45_sql = ${quoteList(m45Sql)}")
            appendLine("m56_sql = ${quoteList(m56Sql)}")
            appendLine("m67_sql = ${quoteList(m67Sql)}")
            append(script)
        }

        val tmpPy = File.createTempFile("room_mig_verify_", ".py")
        try {
            tmpPy.writeText(payloadJson)
            val proc = ProcessBuilder("python", tmpPy.absolutePath)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            val exitCode = proc.waitFor()
            assertEquals("SQLite migration verification script failed: $out", 0, exitCode)
            // 26 existing + 21 v4->v5 + 11 v5->v6 = 58 columns
            assertTrue("Expected 58 recordings columns in: $out", out.contains("\"rec_col_count\": 58"))
            // Verify all 3 auto-named indices
            assertTrue(out.contains("index_recordings_publicExportState"))
            assertTrue(out.contains("index_recordings_syncStatus_createdAt"))
            assertTrue(out.contains("index_recordings_userScope_createdAt"))
            // Legacy analyzed row promoted to COMPLETED
            assertTrue(
                out.contains(
                    "\"rec-v1\": {\"syncStatus\": \"COMPLETED\", \"processingState\": \"COMPLETED\", \"userScope\": \"local\", \"mimeType\": \"audio/mp4\", \"hasAudioTrack\": 1, \"isVideo\": 0, \"publicExportState\": \"NOT_APPLICABLE\", \"mediaValidationState\": \"SAVED_PRIVATE\"}"
                )
            )
            // Unanalyzed row stays LOCAL_CAPTURED / NOT_SUBMITTED
            assertTrue(
                out.contains(
                    "\"rec-unanalyzed\": {\"syncStatus\": \"LOCAL_CAPTURED\", \"processingState\": \"NOT_SUBMITTED\"}"
                )
            )
            // Pending play score sync assertions preserved
            assertTrue(out.contains("\"syncState\""))
            assertTrue(out.contains("\"sess-pending-a\": {\"userScope\": \"user-a\", \"synced\": 0, \"syncState\": \"PENDING\", \"attempts\": 2, \"score\": 85}"))
            assertTrue(out.contains("\"sess-synced-a\": {\"userScope\": \"user-a\", \"synced\": 1, \"syncState\": \"SYNCED\", \"attempts\": 1, \"score\": 88}"))
            assertTrue(out.contains("\"sess-pending-b\": {\"userScope\": \"user-b\", \"synced\": 0, \"syncState\": \"PENDING\", \"attempts\": 0, \"score\": 75}"))
            assertTrue(out.contains("\"pending_a\": [], \"conflict_a\": [\"sess-pending-a\"], \"pending_b\": [\"sess-pending-b\"], \"conflict_b\": []"))
            assertTrue(out.contains("\"counts\": {\"rec\": 2, \"prof\": 1, \"learn\": 1, \"play\": 1, \"state\": 1}"))
            // Migration 6->7 backfills real daily activity grouped by local calendar date.
            assertTrue("Expected daily_activity backfill to match expected rows: $out", out.contains("\"daily_ok\": true"))
            assertTrue("Expected 2 daily_activity rows: $out", out.contains("\"daily_row_count\": 2"))
            assertTrue("Expected 65 backfilled XP (40 play + 25 learn): $out", out.contains("\"daily_total_xp\": 65"))
            assertTrue("Expected 1 backfilled completed level: $out", out.contains("\"daily_total_levels\": 1"))
            assertTrue("Expected 2 backfilled practice minutes: $out", out.contains("\"daily_total_minutes\": 2"))
            assertTrue("Expected 4 backfilled sessions: $out", out.contains("\"daily_total_sessions\": 4"))
            assertTrue(
                "Expected daily_activity columns and PK order: $out",
                out.contains(
                    "\"daily_cols\": [[\"userScope\", \"TEXT\", 1, 1], [\"epochDay\", \"INTEGER\", 1, 2], [\"xpEarned\", \"INTEGER\", 1, 0], [\"levelsCompleted\", \"INTEGER\", 1, 0], [\"practiceMinutes\", \"INTEGER\", 1, 0], [\"practiceSessions\", \"INTEGER\", 1, 0], [\"updatedAtEpochMs\", \"INTEGER\", 1, 0]]"
                )
            )
        } finally {
            tmpPy.delete()
        }
    }

    @Test
    fun productionBuilderRegistersCompleteMigrationChainAndDisablesDestructiveFallback() {
        assertEquals(
            listOf(1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 7),
            FutureYouDatabase.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }
        )

        val dbSource = File("src/main/java/com/yash/futureyou/data/local/FutureYouDatabase.kt")
        assertTrue("Expected FutureYouDatabase.kt at ${dbSource.absolutePath}", dbSource.exists())
        val dbText = dbSource.readText()
        assertFalse(
            "FutureYouDatabase must never silently wipe user data with fallbackToDestructiveMigration()",
            dbText.contains("fallbackToDestructiveMigration")
        )
        assertTrue(dbText.contains(".addMigrations(*ALL_MIGRATIONS)"))
        assertTrue(dbText.contains("version = 7"))
        assertTrue(dbText.contains("DailyActivityEntity::class"))

        val moduleSource = File("src/main/java/com/yash/futureyou/di/DatabaseModule.kt")
        assertTrue("Expected DatabaseModule.kt at ${moduleSource.absolutePath}", moduleSource.exists())
        val moduleText = moduleSource.readText()
        assertFalse(
            "Hilt must not build a separate Room database with its own migration list",
            moduleText.contains("Room.databaseBuilder")
        )
        assertFalse(
            "Hilt must never silently wipe user data with fallbackToDestructiveMigration()",
            moduleText.contains("fallbackToDestructiveMigration")
        )
        assertTrue(
            "Hilt production provider must use the shared FutureYouDatabase builder",
            moduleText.contains("FutureYouDatabase.getInstance(context)")
        )
    }
}
