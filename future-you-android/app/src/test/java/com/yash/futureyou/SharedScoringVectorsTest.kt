package com.yash.futureyou

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yash.futureyou.data.play.LevelProgress
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.PlayUserState
import com.yash.futureyou.data.play.VoiceMeterState
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class SharedScoringVectorsTest {
    private fun loadVectors(): JsonObject {
        val candidates = listOf(
            File("../../shared-content/scoring/test-vectors.json"),
            File("../shared-content/scoring/test-vectors.json"),
            File("shared-content/scoring/test-vectors.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate shared-content/scoring/test-vectors.json from ${File(".").absolutePath}")
        return JsonParser.parseString(file.readText(Charsets.UTF_8)).asJsonObject
    }

    private fun parseDouble(el: JsonElement): Double {
        if (el.isJsonNull) return Double.NaN
        return if (el.isJsonPrimitive && el.asJsonPrimitive.isString) {
            when (el.asString) {
                "NaN" -> Double.NaN
                "Infinity" -> Double.POSITIVE_INFINITY
                "-Infinity" -> Double.NEGATIVE_INFINITY
                else -> el.asString.toDouble()
            }
        } else {
            el.asDouble
        }
    }

    private fun parseNullableDouble(el: JsonElement): Double? =
        if (el.isJsonNull) null else parseDouble(el)

    @Test
    fun loadsCanonicalScoringConfigFromSharedAssets() {
        val bundle = SharedContentCatalog.bundle
        assertFalse(bundle.rejected)
        assertEquals(0.02, bundle.scoringConfig.voice.rmsThreshold, 0.0)
        assertEquals(8, bundle.scoringConfig.quiz.timerSeconds)
        assertEquals(3, bundle.scoringConfig.quiz.lives)
        assertEquals(3, bundle.streakMultipliers.size)
        assertEquals("badge-zero-fillers", bundle.milestoneBadges.zeroFillersBadgeId)
        assertEquals(95, bundle.milestoneBadges.zeroFillersMinScore)
        assertEquals("badge-quest-complete", bundle.milestoneBadges.questCompleteBadgeId)
    }

    @Test
    fun matchesAllSharedScoringAndProgressionVectors() {
        val root = loadVectors()

        for (el in root.getAsJsonArray("clampScore")) {
            val v = el.asJsonObject
            assertEquals(v["expected"].asInt, PlayScoring.clampScore(parseDouble(v["input"])))
        }

        for (el in root.getAsJsonArray("voiceRmsBytes")) {
            val v = el.asJsonObject
            val arr = v.getAsJsonArray("bytes")
            val bytes = ByteArray(arr.size()) { i -> arr[i].asInt.toByte() }
            val actual = PlayScoring.computeRms(bytes)
            assertTrue(
                "RMS mismatch: expected=${v["expected"].asDouble}, actual=$actual",
                abs(actual - v["expected"].asDouble) <= v["tolerance"].asDouble
            )
        }

        for (el in root.getAsJsonArray("voiceActivity")) {
            val v = el.asJsonObject
            assertEquals(v["expected"].asBoolean, PlayScoring.isVoiceActivity(parseDouble(v["rms"])))
        }

        for (el in root.getAsJsonArray("speakingSeconds")) {
            val v = el.asJsonObject
            val meterState = when (v["meterState"].asString) {
                "active" -> VoiceMeterState.ACTIVE
                "unavailable" -> VoiceMeterState.UNAVAILABLE
                else -> VoiceMeterState.IDLE
            }
            val actual = PlayScoring.resolveSpeakingSeconds(
                needsMic = v["needsMic"].asBoolean,
                meterState = meterState,
                detectedSeconds = parseDouble(v["detectedSeconds"]),
                capturedSeconds = parseDouble(v["capturedSeconds"])
            )
            assertEquals(v["expected"].asDouble, actual, 0.000001)
        }

        for (el in root.getAsJsonArray("stars")) {
            val v = el.asJsonObject
            val level = PlayLevelsData.allLevels.firstOrNull { it.id == v["levelId"].asString }
            assertNotNull(level)
            assertEquals(v["expected"].asInt, PlayScoring.computeStars(parseDouble(v["score"]), level!!))
        }

        for (el in root.getAsJsonArray("scoreBreakdown")) {
            val v = el.asJsonObject
            val level = PlayLevelsData.allLevels.firstOrNull { it.id == v["levelId"].asString }
            assertNotNull(level)
            val bd = PlayScoring.buildScoreBreakdown(
                level = level!!,
                warmup = v["warmup"].asInt,
                seconds = parseDouble(v["seconds"]),
                covered = v["covered"].asInt
            )
            assertEquals(v["expectedTotal"].asInt, bd.total)
            val expectedPts = v.getAsJsonArray("expectedPoints").map { it.asInt }
            assertEquals(expectedPts, bd.parts.map { it.points })
            if (v.has("expectedSpeakingDetail") && !v["expectedSpeakingDetail"].isJsonNull) {
                assertEquals(v["expectedSpeakingDetail"].asString, bd.parts[1].detail)
            }
            if (v.has("expectedDetailContains") && !v["expectedDetailContains"].isJsonNull) {
                assertTrue(bd.parts[0].detail.contains(v["expectedDetailContains"].asString))
            }
        }

        for (el in root.getAsJsonArray("quizScore")) {
            val v = el.asJsonObject
            val actual = PlayScoring.computeQuizScore(
                finalCorrect = v["finalCorrect"].asInt,
                total = v["total"].asInt,
                bestStreak = v["bestStreak"].asInt,
                finalPoints = v["finalPoints"].asInt
            )
            assertEquals(v["expected"].asInt, actual)
        }

        for (el in root.getAsJsonArray("fillerHuntScore")) {
            val v = el.asJsonObject
            val actual = PlayScoring.computeFillerHuntScore(
                found = v["found"].asInt,
                totalFillers = v["totalFillers"].asInt,
                wrongTaps = v["wrongTaps"].asInt
            )
            assertEquals(v["expected"].asInt, actual)
        }

        for (el in root.getAsJsonArray("breathingScore")) {
            val v = el.asJsonObject
            val actual = PlayScoring.computeBreathingScore(
                hits = v["hits"].asInt,
                bestCombo = v["bestCombo"].asInt
            )
            assertEquals(v["expected"].asInt, actual)
        }

        for (el in root.getAsJsonArray("streakMultiplier")) {
            val v = el.asJsonObject
            val days = v["streakDays"].asInt
            assertEquals(v["expectedMultiplier"].asDouble, PlayScoring.getStreakMultiplier(days), 0.000001)
            assertEquals(v["expectedLabel"].asString, PlayScoring.getStreakMultiplierLabel(days))
        }

        for (el in root.getAsJsonArray("playerLevel")) {
            val v = el.asJsonObject
            val info = PlayScoring.calculatePlayerLevel(v["xp"].asInt)
            assertEquals(v["expectedLevel"].asInt, info.level)
            assertEquals(v["expectedTitle"].asString, info.currentRank.title)
            assertEquals(v["expectedProgressPercent"].asInt, info.progressPercent)
            assertEquals(v["expectedXpNeeded"].asInt, info.xpNeededForNextLevel)
        }

        for (el in root.getAsJsonArray("replayXp")) {
            val v = el.asJsonObject
            val actual = PlayScoring.computeReplayXp(
                xpReward = v["xpReward"].asInt,
                firstClear = v["firstClear"].asBoolean,
                cleared = v["cleared"].asBoolean,
                previousStars = v["previousStars"].asInt,
                nextStars = v["nextStars"].asInt,
                previousBestScore = v["previousBestScore"].asInt,
                safeScore = v["safeScore"].asInt,
                streakDays = v["streakDays"].asInt
            )
            assertEquals(v["expected"].asInt, actual)
        }

        for (el in root.getAsJsonArray("dailyReflectionXp")) {
            val v = el.asJsonObject
            val reward = PlayScoring.computeDailyReflectionXp(
                score = parseNullableDouble(v["score"]),
                streakDays = v["streakDays"].asInt
            )
            assertEquals(v["expectedXp"].asInt, reward.xpEarned)
            assertEquals(v["expectedZeroFillers"].asBoolean, reward.zeroFillersEligible)
        }

        for (el in root.getAsJsonArray("badgeEligibility")) {
            val v = el.asJsonObject
            assertEquals(
                v["expectedZeroFillers"].asBoolean,
                PlayScoring.isZeroFillerEligible(parseNullableDouble(v["score"]))
            )
        }
    }

    @Test
    fun enforcesSessionIdempotencyReplayAndStreakBadges() {
        val level1 = PlayLevelsData.allLevels.firstOrNull { it.id == "level-calm-grounded" }!!
        val first = PlayScoring.applyLevelResult(
            currentProgress = emptyMap(),
            currentUserState = PlayUserState(),
            levelId = level1.id,
            rawScore = 47, // Level 1 unlockAfterScore=45, +8 for two stars, +15 for three stars.
            sessionId = "sess-1",
            nowEpochMs = 1_760_000_000_000L
        )
        assertEquals(40, first.result.xpEarned)
        assertEquals(40, first.nextUserState.xp)
        assertEquals(1, first.nextProgress[level1.id]?.stars)

        // Duplicate session submission must award zero XP and zero duplicate badges.
        val dup = PlayScoring.applyLevelResult(
            currentProgress = first.nextProgress,
            currentUserState = first.nextUserState,
            levelId = level1.id,
            rawScore = 100,
            sessionId = "sess-1",
            nowEpochMs = 1_760_000_001_000L
        )
        assertTrue(dup.result.alreadyClaimed)
        assertEquals(0, dup.result.xpEarned)
        assertEquals(40, dup.nextUserState.xp)
        assertEquals(47, dup.nextProgress[level1.id]?.bestScore)

        // Lower replay score with new sessionId must not decrease bestScore or award XP.
        val lower = PlayScoring.applyLevelResult(
            currentProgress = first.nextProgress,
            currentUserState = first.nextUserState,
            levelId = level1.id,
            rawScore = 46,
            sessionId = "sess-2",
            nowEpochMs = 1_760_000_002_000L
        )
        assertEquals(0, lower.result.xpEarned)
        assertEquals(47, lower.nextProgress[level1.id]?.bestScore)

        // Improved replay with +2 stars (1 -> 3) pays 20% * 2 = 40% of 40 = 16 XP.
        val improved = PlayScoring.applyLevelResult(
            currentProgress = lower.nextProgress,
            currentUserState = lower.nextUserState,
            levelId = level1.id,
            rawScore = 96,
            sessionId = "sess-3",
            nowEpochMs = 1_760_000_003_000L
        )
        assertEquals(16, improved.result.xpEarned)
        assertEquals(56, improved.nextUserState.xp)
        assertTrue(improved.nextUserState.badges.contains("badge-zero-fillers"))

        // Quest-complete badge triggers only once all 18 levels are completed.
        val allExceptLast = PlayLevelsData.allLevels.dropLast(1).associate { lvl ->
            lvl.id to LevelProgress(
                bestScore = lvl.unlockAfterScore,
                stars = 1,
                attempts = 1,
                status = LevelStatus.COMPLETED,
                completedAt = "2026-12-01T00:00:00.000Z"
            )
        }
        val lastLevel = PlayLevelsData.allLevels.last()
        val questDone = PlayScoring.applyLevelResult(
            currentProgress = allExceptLast,
            currentUserState = PlayUserState(xp = 500, streak = 6, lastActiveDate = PlayScoring.isoDateYesterday(PlayScoring.isoDateToday(1_760_000_000_000L))),
            levelId = lastLevel.id,
            rawScore = lastLevel.unlockAfterScore,
            sessionId = "sess-final",
            nowEpochMs = 1_760_000_000_000L
        )
        assertEquals(7, questDone.nextUserState.streak)
        assertTrue(questDone.nextUserState.badges.contains("badge-streak-3"))
        assertTrue(questDone.nextUserState.badges.contains("badge-streak-7"))
        assertFalse(questDone.nextUserState.badges.contains("badge-streak-30"))
        assertTrue(questDone.nextUserState.badges.contains("badge-quest-complete"))
        // Level 18 xpReward (175) * 7-day streak (1.2) = 210.
        assertEquals(210, questDone.result.xpEarned)
    }

    @Test
    fun enforcesXpTrustBreakdownAccountingInvariantsAcrossAllScenarios() {
        fun assertInvariants(b: PlayScoring.XpTrustBreakdown, expectedTotal: Int) {
            assertEquals(expectedTotal, b.totalDisplayXp)
            assertEquals(b.totalDisplayXp, b.historicalXp + b.clientRecordedXp + b.pendingOfflineXp)
            if (b.serverSummaryStatus == PlayScoring.ServerSummaryStatus.LOADED) {
                assertNotNull(b.serverDerivedXp)
                assertTrue(b.verifiedXp <= b.serverDerivedXp!!)
                assertEquals(b.serverDerivedXp, b.verifiedXp + b.unverifiedServerDerivedXp!!)
            } else {
                assertEquals(null, b.serverDerivedXp)
                assertEquals(null, b.unverifiedServerDerivedXp)
                assertEquals(0, b.verifiedXp)
            }
        }

        // 1. Historical XP + no server ledger
        val hist = PlayScoring.computeXpTrustBreakdown(
            userState = PlayUserState(xp = 120, legacyBaseXp = 120, xpEvents = emptyMap()),
            pendingSubmissions = emptyList(),
            serverDerivedXp = null,
            verifiedXp = 0,
            serverSummaryStatus = PlayScoring.ServerSummaryStatus.IDLE
        )
        assertInvariants(hist, 120)
        assertEquals(120, hist.historicalXp)

        // 2. Pending offline XP (48 with streak vs 40 canonical estimate), then accepted -> pendingOfflineXp drops to 0
        val pending = PlayScoring.computeXpTrustBreakdown(
            userState = PlayUserState(xp = 48, xpEvents = mapOf("sess-1" to 48)),
            pendingSubmissions = listOf("sess-1" to 40),
            serverDerivedXp = null,
            verifiedXp = 0,
            serverSummaryStatus = PlayScoring.ServerSummaryStatus.UNAVAILABLE
        )
        assertInvariants(pending, 48)
        assertEquals(48, pending.pendingOfflineXp)
        assertEquals(0, pending.clientRecordedXp)

        val accepted = PlayScoring.computeXpTrustBreakdown(
            userState = PlayUserState(xp = 48, xpEvents = mapOf("sess-1" to 48)),
            pendingSubmissions = emptyList(),
            serverDerivedXp = 40,
            verifiedXp = 0,
            serverSummaryStatus = PlayScoring.ServerSummaryStatus.LOADED
        )
        assertInvariants(accepted, 48)
        assertEquals(0, accepted.pendingOfflineXp)
        assertEquals(48, accepted.clientRecordedXp)
        assertEquals(40, accepted.serverDerivedXp)

        // 3. Error / unavailable never expose stale server totals
        val errored = PlayScoring.computeXpTrustBreakdown(
            userState = PlayUserState(xp = 140, legacyBaseXp = 100, xpEvents = mapOf("sess-1" to 40)),
            pendingSubmissions = emptyList(),
            serverDerivedXp = 40,
            verifiedXp = 40,
            serverSummaryStatus = PlayScoring.ServerSummaryStatus.ERROR
        )
        assertInvariants(errored, 140)
        assertEquals(0, errored.verifiedXp)
    }
}
