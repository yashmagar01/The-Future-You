package com.yash.futureyou

import com.yash.futureyou.audio.KivoAudioPaths
import com.yash.futureyou.audio.LevelVoiceResolver
import com.yash.futureyou.data.play.PlayLevelsData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regression guard for the stale level-audio mismatch: the old positional
 * `audio/play/levels/levelN.mp3` files belonged to the previous catalog order, so playing
 * `level3.mp3` for the new Level 3 (Read Out Loud) could actually play the old 7 Cs topic.
 *
 * The catalog now carries an explicit semantic [com.yash.futureyou.data.play.PlayLevel.voiceAssetPath]
 * per level, the resolver hard-blocks legacy positional clips, and missing clips stay silent.
 */
class LevelVoiceMappingTest {

    @Test
    fun everyCatalogLevelDeclaresAnExplicitSemanticClipMatchingItsOwnNumber() {
        val levels = PlayLevelsData.allLevels
        assertEquals("Expected 18 canonical levels", 18, levels.size)

        levels.forEach { level ->
            val path = level.voiceAssetPath
            assertNotNull("Level ${level.level} (${level.id}) must declare voiceAssetPath", path)
            assertEquals(
                "Level ${level.level} must map to its own semantic clip",
                KivoAudioPaths.semanticLevel(level.level),
                path
            )
            assertTrue(
                "Semantic clip must live under audio/play/levels: $path",
                path!!.startsWith("audio/play/levels/kivo_level_")
            )
            assertFalse("No legacy positional clip allowed: $path", LevelVoiceResolver.isLegacyPositional(path))
        }

        // The exact reported bug: Level 3 Read Out Loud must never resolve to old 7 Cs audio.
        val readOutLoud = levels.first { it.level == 3 }
        assertEquals("Read Out Loud", readOutLoud.title)
        assertEquals("audio/play/levels/kivo_level_03.wav", readOutLoud.voiceAssetPath)
        assertFalse(readOutLoud.voiceAssetPath!!.contains("level3.mp3"))

        // The old 7 Cs topic now lives at Level 7 and must use the Level 7 clip.
        val sevenCs = levels.first { it.title.startsWith("The 7 Cs") }
        assertEquals(7, sevenCs.level)
        assertEquals("audio/play/levels/kivo_level_07.wav", sevenCs.voiceAssetPath)
    }

    @Test
    fun onboardingConstantsPointToTheNewSemanticWavClips() {
        assertEquals(
            "audio/onboarding/kivo_onboarding_reality_check.wav",
            KivoAudioPaths.ONBOARDING_REALITY_CHECK
        )
        assertEquals(
            "audio/onboarding/kivo_onboarding_disappointed.wav",
            KivoAudioPaths.ONBOARDING_DISAPPOINTED
        )
    }

    @Test
    fun resolverUsesTheExplicitExistingClip() {
        val files = setOf("audio/play/levels/kivo_level_03.wav")
        val resolved = LevelVoiceResolver.resolve(
            configuredPath = "audio/play/levels/kivo_level_03.wav",
            levelNumber = 3,
            assetExists = { it in files }
        )
        assertEquals("audio/play/levels/kivo_level_03.wav", resolved)
    }

    @Test
    fun resolverSupportsWavMp3AndOggExtensionVariants() {
        val oggOnDisk = setOf("audio/play/levels/kivo_level_05.ogg")
        assertEquals(
            "audio/play/levels/kivo_level_05.ogg",
            LevelVoiceResolver.resolve("audio/play/levels/kivo_level_05.wav", 5) { it in oggOnDisk }
        )

        val mp3OnDisk = setOf("audio/play/levels/kivo_level_07.mp3")
        assertEquals(
            "audio/play/levels/kivo_level_07.mp3",
            LevelVoiceResolver.resolve("audio/play/levels/kivo_level_07.wav", 7) { it in mp3OnDisk }
        )
    }

    @Test
    fun resolverFallsBackToSemanticDefaultWhenCatalogPathBlank() {
        val files = setOf("audio/play/levels/kivo_level_12.wav")
        val resolved = LevelVoiceResolver.resolve(null, 12) { it in files }
        assertEquals("audio/play/levels/kivo_level_12.wav", resolved)
    }

    @Test
    fun resolverStaysSilentWhenTheSemanticClipIsMissing() {
        val resolved = LevelVoiceResolver.resolve(
            configuredPath = "audio/play/levels/kivo_level_18.wav",
            levelNumber = 18,
            assetExists = { false }
        )
        assertNull("Missing future clip must resolve to null (silence), never a legacy file", resolved)
    }

    @Test
    fun resolverNeverSelectsLegacyPositionalClipsEvenIfTheyExist() {
        // Simulate the old packaged assets still being present on disk.
        val legacyOnly = setOf("audio/play/levels/level3.mp3", "audio/play/levels/level7.mp3")

        val staleConfig = LevelVoiceResolver.resolve(
            configuredPath = "audio/play/levels/level3.mp3",
            levelNumber = 3,
            assetExists = { it in legacyOnly }
        )
        assertNull("A stale legacy voiceAssetPath must be blocked", staleConfig)

        val blankConfig = LevelVoiceResolver.resolve(
            configuredPath = null,
            levelNumber = 3,
            assetExists = { it in legacyOnly }
        )
        assertNull("The semantic default must not fall back to levelN.mp3", blankConfig)
    }

    @Test
    fun legacyDetectorRecognisesOnlyOldPositionalNaming() {
        assertTrue(LevelVoiceResolver.isLegacyPositional("audio/play/levels/level7.mp3"))
        assertTrue(LevelVoiceResolver.isLegacyPositional("level18.wav"))
        assertTrue(LevelVoiceResolver.isLegacyPositional("audio/play/levels/level2.ogg"))
        assertFalse(LevelVoiceResolver.isLegacyPositional("audio/play/levels/kivo_level_07.wav"))
        assertFalse(LevelVoiceResolver.isLegacyPositional("audio/play/feedback/level_complete.mp3"))
        assertFalse(LevelVoiceResolver.isLegacyPositional(null))
        assertFalse(LevelVoiceResolver.isLegacyPositional(""))
    }

    @Test
    fun packagedAssetsShipSemanticClipsAndNoStalePositionalFiles() {
        val levelsDir = File("src/main/assets/audio/play/levels")
        assertTrue("Expected levels assets dir at ${levelsDir.absolutePath}", levelsDir.isDirectory)
        val levelFiles = levelsDir.listFiles()?.map { it.name }.orEmpty()

        listOf(
            "kivo_level_01.wav",
            "kivo_level_02.wav",
            "kivo_level_03.wav",
            "kivo_level_04.wav"
        ).forEach { name ->
            assertTrue("Delivered clip missing from assets: $name", name in levelFiles)
        }

        val stale = levelFiles.filter { name ->
            Regex("level\\d+\\.(mp3|wav|ogg)", RegexOption.IGNORE_CASE).matches(name)
        }
        assertTrue("Stale positional clips must be removed, found: $stale", stale.isEmpty())

        val onboardingDir = File("src/main/assets/audio/onboarding")
        val onboardingFiles = onboardingDir.listFiles()?.map { it.name }.orEmpty()
        assertTrue("kivo_onboarding_reality_check.wav missing", "kivo_onboarding_reality_check.wav" in onboardingFiles)
        assertTrue("kivo_onboarding_disappointed.wav missing", "kivo_onboarding_disappointed.wav" in onboardingFiles)
        assertFalse("Replaced reality_check.mp3 should be removed", "reality_check.mp3" in onboardingFiles)
        assertFalse("Replaced disappointed.mp3 should be removed", "disappointed.mp3" in onboardingFiles)
    }
}
