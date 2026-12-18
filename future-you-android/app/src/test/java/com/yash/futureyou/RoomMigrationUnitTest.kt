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
 * [FutureYouDatabase.MIGRATION_1_2], [FutureYouDatabase.MIGRATION_2_3], and
 * [FutureYouDatabase.MIGRATION_3_4] against a real SQLite 3.x database fixture.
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
    fun v3FixtureMigratesToV4InRealSqlitePreservingRowsAndBackfillingSynced() {
        val m12Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_1_2.migrate(it) }
        val m23Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_2_3.migrate(it) }
        val m34Sql = captureMigrationSql { FutureYouDatabase.MIGRATION_3_4.migrate(it) }

        assertTrue(m34Sql.any { it.contains("ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'PENDING'") })
        assertTrue(m34Sql.any { it.contains("SET `syncState` = 'SYNCED' WHERE `synced` = 1") })

        val script = buildString {
            appendLine("import json, sqlite3")
            appendLine("conn = sqlite3.connect(':memory:')")
            appendLine("cur = conn.cursor()")
            appendLine("# Create v1 legacy recordings + user_profiles tables")
            appendLine("cur.execute('''CREATE TABLE recordings (id TEXT NOT NULL PRIMARY KEY, prompt TEXT NOT NULL, promptCategory TEXT NOT NULL, audioPath TEXT NOT NULL, durationSeconds INTEGER NOT NULL, transcript TEXT NOT NULL, confidenceScore INTEGER NOT NULL, clarityScore INTEGER NOT NULL, pacingScore INTEGER NOT NULL, fillerWordsScore INTEGER NOT NULL, overallScore INTEGER NOT NULL, fillerWordsCount INTEGER NOT NULL, wordsPerMinute REAL NOT NULL, feedback TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)''')")
            appendLine("cur.execute('''CREATE TABLE user_profiles (id TEXT NOT NULL PRIMARY KEY, email TEXT NOT NULL, displayName TEXT NOT NULL, photoUrl TEXT NOT NULL, role TEXT NOT NULL, primaryGoal TEXT NOT NULL, selectedTopics TEXT NOT NULL, speakingStyle TEXT NOT NULL, comfortLevel TEXT NOT NULL, preferredLengthMinutes INTEGER NOT NULL, languages TEXT NOT NULL, hasCompletedOnboarding INTEGER NOT NULL, totalRecordings INTEGER NOT NULL, totalDurationSeconds INTEGER NOT NULL, currentStreak INTEGER NOT NULL, longestStreak INTEGER NOT NULL, lastRecordingDate INTEGER, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)''')")
            appendLine("cur.execute(\"INSERT INTO recordings VALUES ('rec-v1','Tell me about yourself','general','/a.m4a',30,'hi',80,81,82,83,84,0,120.0,'good',1700000000000,1700000000000)\")")
            appendLine("cur.execute(\"INSERT INTO user_profiles VALUES ('current_user','a@example.com','Alice','','','','[]','','',2,'[]',1,1,30,2,3,1700000000000,1700000000000,1700000000000)\")")
            appendLine("for stmt in m12_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("for stmt in m23_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("# Seed v3 user data across Learn, Play, UserState, and PendingPlayScore (synced=0 & synced=1 across users)")
            appendLine("cur.execute(\"INSERT INTO learn_progress VALUES ('user-a','learn-1',1,3,25,0,'2026-12-18T10:00:00Z',1735689600000,0)\")")
            appendLine("cur.execute(\"INSERT INTO play_level_progress VALUES ('user-a','level-calm-grounded',85,3,1,'completed','2026-12-18T10:05:00Z',1735689601000,0)\")")
            appendLine("cur.execute(\"INSERT INTO play_user_state VALUES ('user-a',120,40,'{}','[]','{}',2,2,'2026-12-18','[]',1735689601000,0)\")")
            appendLine("cur.execute(\"INSERT INTO pending_play_score_sync VALUES ('sess-pending-a','user-a','level-calm-grounded',1,85,3,40,'Alice',2,'Timeout',1735689600000,0)\")")
            appendLine("cur.execute(\"INSERT INTO pending_play_score_sync VALUES ('sess-synced-a','user-a','level-build-confidence',2,88,3,45,'Alice',1,NULL,1735689601000,1)\")")
            appendLine("cur.execute(\"INSERT INTO pending_play_score_sync VALUES ('sess-pending-b','user-b','level-calm-grounded',1,75,2,40,'Bob',0,NULL,1735689602000,0)\")")
            appendLine("for stmt in m34_sql:")
            appendLine("    cur.execute(stmt)")
            appendLine("cols = [r[1] for r in cur.execute('PRAGMA table_info(pending_play_score_sync)').fetchall()]")
            appendLine("rows = {r[0]: {'userScope': r[1], 'synced': r[11], 'syncState': r[12], 'attempts': r[8], 'score': r[4]} for r in cur.execute('SELECT * FROM pending_play_score_sync').fetchall()}")
            appendLine("# Simulate quarantining user-a pending row after 409 conflict and test DAO SQL predicates")
            appendLine("cur.execute(\"UPDATE pending_play_score_sync SET syncState = 'CONFLICT_FAILED', lastError = 'Conflict (409)' WHERE sessionId = 'sess-pending-a'\")")
            appendLine("pending_a = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-a' AND synced = 0 AND syncState = 'PENDING'\").fetchall()]")
            appendLine("conflict_a = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-a' AND synced = 0 AND syncState = 'CONFLICT_FAILED'\").fetchall()]")
            appendLine("pending_b = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-b' AND synced = 0 AND syncState = 'PENDING'\").fetchall()]")
            appendLine("conflict_b = [r[0] for r in cur.execute(\"SELECT sessionId FROM pending_play_score_sync WHERE userScope = 'user-b' AND synced = 0 AND syncState = 'CONFLICT_FAILED'\").fetchall()]")
            appendLine("counts = {'rec': cur.execute('SELECT COUNT(*) FROM recordings').fetchone()[0], 'prof': cur.execute('SELECT COUNT(*) FROM user_profiles').fetchone()[0], 'learn': cur.execute('SELECT COUNT(*) FROM learn_progress').fetchone()[0], 'play': cur.execute('SELECT COUNT(*) FROM play_level_progress').fetchone()[0], 'state': cur.execute('SELECT COUNT(*) FROM play_user_state').fetchone()[0]}")
            appendLine("print(json.dumps({'cols': cols, 'rows': rows, 'pending_a': pending_a, 'conflict_a': conflict_a, 'pending_b': pending_b, 'conflict_b': conflict_b, 'counts': counts}))")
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
            assertTrue(out.contains("\"syncState\""))
            assertTrue(out.contains("\"sess-pending-a\": {\"userScope\": \"user-a\", \"synced\": 0, \"syncState\": \"PENDING\", \"attempts\": 2, \"score\": 85}"))
            assertTrue(out.contains("\"sess-synced-a\": {\"userScope\": \"user-a\", \"synced\": 1, \"syncState\": \"SYNCED\", \"attempts\": 1, \"score\": 88}"))
            assertTrue(out.contains("\"sess-pending-b\": {\"userScope\": \"user-b\", \"synced\": 0, \"syncState\": \"PENDING\", \"attempts\": 0, \"score\": 75}"))
            assertTrue(out.contains("\"pending_a\": [], \"conflict_a\": [\"sess-pending-a\"], \"pending_b\": [\"sess-pending-b\"], \"conflict_b\": []"))
            assertTrue(out.contains("\"counts\": {\"rec\": 1, \"prof\": 1, \"learn\": 1, \"play\": 1, \"state\": 1}"))
        } finally {
            tmpPy.delete()
        }
    }

    @Test
    fun databaseBuilderDisablesDestructiveUpgradeFallback() {
        val dbSource = File("src/main/java/com/yash/futureyou/data/local/FutureYouDatabase.kt")
        assertTrue("Expected FutureYouDatabase.kt at ${dbSource.absolutePath}", dbSource.exists())
        val text = dbSource.readText()
        assertFalse(
            "FutureYouDatabase must never silently wipe user data with fallbackToDestructiveMigration()",
            text.contains("fallbackToDestructiveMigration")
        )
        assertTrue(text.contains(".addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)"))
    }
}
