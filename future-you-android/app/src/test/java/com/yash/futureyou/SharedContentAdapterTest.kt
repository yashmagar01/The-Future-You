package com.yash.futureyou

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.yash.futureyou.data.learn.FlashLessonsData
import com.yash.futureyou.data.learn.LessonCard
import com.yash.futureyou.data.play.GameKind
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayTaskType
import com.yash.futureyou.data.sharedcontent.CompatibilityIssueCode
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedContentAdapterTest {

    private val gson = Gson()

    @Test
    fun catalogsLoadCanonical18Lessons18Levels35Badges10RanksWithZeroIssues() {
        val bundle = SharedContentCatalog.bundle

        assertEquals("1.0.0", bundle.version.contentVersion)
        assertEquals(18, bundle.version.learnLessonCount)
        assertEquals(18, bundle.version.playLevelCount)
        assertEquals(35, bundle.version.badgeCount)
        assertEquals(10, bundle.version.rankCount)
        assertTrue("Unexpected compatibility issues: ${bundle.compatibilityIssues}", bundle.compatibilityIssues.isEmpty())

        assertEquals(18, FlashLessonsData.allLessons.size)
        assertEquals(18, FlashLessonsData.orderedByLadder.size)
        assertEquals(18, FlashLessonsData.allLessons.map { it.id }.toSet().size)
        assertEquals(9, FlashLessonsData.findById("eye-contact-body-language")?.cards?.size)
        assertEquals(8, FlashLessonsData.findById("voice-3p")?.cards?.size)
        assertEquals(8, FlashLessonsData.findById("storytelling-car")?.cards?.size)
        assertEquals(8, FlashLessonsData.findById("thinking-fast-under-pressure")?.cards?.size)

        assertEquals(18, PlayLevelsData.allLevels.size)
        assertEquals(18, PlayLevelsData.allLevels.map { it.id }.toSet().size)
        assertEquals((1..18).toList(), PlayLevelsData.allLevels.map { it.level })
        assertEquals(35, PlayLevelsData.allBadges.size)
        assertEquals(35, PlayLevelsData.allBadges.map { it.id }.toSet().size)
        assertEquals(10, PlayLevelsData.playerRanks.size)
        assertEquals(12, PlayLevelsData.taskBadgeIds.size)
    }

    @Test
    fun packagedAndroidAssetsMatchCanonicalJsonIdsAndVersions() {
        val loader = SharedContentCatalog::class.java.classLoader!!
        val learnRaw = gson.fromJson(
            loader.getResourceAsStream("shared-content/learn/lessons.json")!!.bufferedReader().use { it.readText() },
            JsonObject::class.java
        )
        val playRaw = gson.fromJson(
            loader.getResourceAsStream("shared-content/play/levels.json")!!.bufferedReader().use { it.readText() },
            JsonObject::class.java
        )

        val learnIds = learnRaw.getAsJsonArray("lessons").map { it.asJsonObject.get("id").asString }
        val playIds = playRaw.getAsJsonArray("levels").map { it.asJsonObject.get("id").asString }

        assertEquals(learnIds, FlashLessonsData.orderedByLadder.map { it.id })
        assertEquals(playIds, PlayLevelsData.allLevels.map { it.id })
        for (level in PlayLevelsData.allLevels) {
            assertTrue(level.game.isSupported)
            assertNotNull(PlayLevelsData.allBadges.firstOrNull { it.title == level.badge })
        }
    }

    @Test
    fun versionCompatibilityRejectsUnsupportedMajorAndMalformedVersions() {
        assertTrue(SharedContentCatalog.checkVersionCompatibility(1, "1.0.0").compatible)
        assertFalse(SharedContentCatalog.checkVersionCompatibility(1, "2.0.0").compatible)
        assertFalse(SharedContentCatalog.checkVersionCompatibility(99, "1.0.0").compatible)
        assertFalse(SharedContentCatalog.checkVersionCompatibility(1, "bad-ver").compatible)
    }

    @Test
    fun unknownGameKindAndUnknownCardKindDegradeSafelyWithoutCrashing() {
        val loader = SharedContentCatalog::class.java.classLoader!!
        val versionJson = """{"schemaVersion":1,"contentVersion":"2.0.0","supportedMajorVersions":[1]}"""
        val learnJson = loader.getResourceAsStream("shared-content/learn/lessons.json")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
            .replace("\"kind\": \"recap\"", "\"kind\": \"future_interactive_recap\"")
        val playJson = loader.getResourceAsStream("shared-content/play/levels.json")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
            .replace("\"kind\": \"breathing\"", "\"kind\": \"hologram_coach\"")
        val progressionJson = loader.getResourceAsStream("shared-content/scoring/progression.json")!!
            .bufferedReader(Charsets.UTF_8).use { it.readText() }

        val bundle = SharedContentCatalog.parseFromJson(
            versionJson = versionJson,
            learnJson = learnJson,
            playJson = playJson,
            progressionJson = progressionJson
        )

        val level1 = bundle.playLevels.first()
        assertEquals(GameKind.UNSUPPORTED, level1.game.kind)
        assertEquals("hologram_coach", level1.game.rawKind)
        assertFalse(level1.game.isSupported)

        val unsupportedCards = bundle.orderedLearnLessons.flatMap { it.cards }.filterIsInstance<LessonCard.Unsupported>()
        assertEquals(18, unsupportedCards.size)
        assertEquals("future_interactive_recap", unsupportedCards.first().rawKind)

        val issueCodes = bundle.compatibilityIssues.map { it.code }.toSet()
        assertTrue(issueCodes.contains(CompatibilityIssueCode.UNSUPPORTED_CONTENT_VERSION))
        assertTrue(issueCodes.contains(CompatibilityIssueCode.UNSUPPORTED_GAME_KIND))
        assertTrue(issueCodes.contains(CompatibilityIssueCode.UNSUPPORTED_CARD_KIND))
        assertEquals(12, PlayTaskType.entries.size)
    }
}
