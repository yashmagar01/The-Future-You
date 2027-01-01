package com.yash.futureyou

import com.yash.futureyou.audio.KivoAudioPaths
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.defaultContentDescription
import com.yash.futureyou.presentation.onboarding.ONBOARDING_AUDIO_DIR
import com.yash.futureyou.presentation.onboarding.OnboardingBeatAccent
import com.yash.futureyou.presentation.onboarding.OnboardingStep
import com.yash.futureyou.presentation.onboarding.onboardingBeatFor
import com.yash.futureyou.presentation.onboarding.onboardingBeats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingBeatTest {

    private val role = "student"
    private val goal = "build unshakable confidence"
    private val beats = onboardingBeats(role, goal)

    @Test
    fun catalogMatchesEveryOnboardingStepInOrder() {
        assertEquals(OnboardingStep.entries.size, beats.size)
        OnboardingStep.entries.forEachIndexed { index, step ->
            val beat = onboardingBeatFor(step, role, goal)
            assertEquals(beats[index], beat)
            assertEquals(step.name.lowercase(), beat.id)
            assertTrue("${beat.id} title must not be blank", beat.title.isNotBlank())
            assertTrue("${beat.id} body must not be blank", beat.body.isNotBlank())
        }
        assertEquals(beats.size, beats.map { it.id }.toSet().size)
    }

    @Test
    fun storyBeatsCarryTheIntendedEmotionalArc() {
        fun moodOf(step: OnboardingStep) = onboardingBeatFor(step, role, goal).mood
        assertEquals(CompanionMood.WELCOMING, moodOf(OnboardingStep.WELCOME))
        assertEquals(CompanionMood.SERIOUS, moodOf(OnboardingStep.REALITY_CHECK))
        assertEquals(CompanionMood.DISAPPOINTED, moodOf(OnboardingStep.MISSED_OPPORTUNITIES))
        assertEquals(CompanionMood.EMPATHETIC, moodOf(OnboardingStep.COMFORTING_HOPE))
        assertEquals(CompanionMood.CELEBRATING, moodOf(OnboardingStep.EXCITED_PATHWAY))
        assertEquals(CompanionMood.ENCOURAGING, moodOf(OnboardingStep.MEET_FUTURE_YOU))
        assertEquals(CompanionMood.CELEBRATING, moodOf(OnboardingStep.COMPLETION))
        assertEquals(OnboardingBeatAccent.AMBER, onboardingBeatFor(OnboardingStep.REALITY_CHECK, role, goal).accentTone)
        assertEquals(OnboardingBeatAccent.SLATE, onboardingBeatFor(OnboardingStep.MISSED_OPPORTUNITIES, role, goal).accentTone)
    }

    @Test
    fun narrationBeatsUseCompressedClipsUnderTheOnboardingAudioFolder() {
        val voiceBeats = beats.filter { !it.voiceAssetPath.isNullOrBlank() }
        assertEquals(
            setOf(
                OnboardingStep.WELCOME,
                OnboardingStep.REALITY_CHECK,
                OnboardingStep.MISSED_OPPORTUNITIES,
                OnboardingStep.COMFORTING_HOPE,
                OnboardingStep.EXCITED_PATHWAY,
                OnboardingStep.MEET_FUTURE_YOU,
                OnboardingStep.COMPLETION
            ).map { it.name.lowercase() }.toSet(),
            voiceBeats.map { it.id }.toSet()
        )
        voiceBeats.forEach { beat ->
            val path = beat.voiceAssetPath!!
            assertTrue("$path must live under $ONBOARDING_AUDIO_DIR/", path.startsWith("$ONBOARDING_AUDIO_DIR/"))
            assertTrue(
                "$path must be a bundled voice clip (.wav/.mp3/.ogg)",
                path.endsWith(".wav") || path.endsWith(".ogg") || path.endsWith(".mp3")
            )
        }
        // Form steps stay voice-free so Kivo never talks over a choice the user is making.
        OnboardingStep.entries
            .filter { it.name.lowercase() !in voiceBeats.map { b -> b.id }.toSet() }
            .map { onboardingBeatFor(it, role, goal) }
            .forEach { beat ->
                assertFalse(beat.hasVoice)
                assertFalse(beat.showsVoicePill)
            }
    }

    @Test
    fun everyStoryBeatMapsToItsMatchingBundledVoiceClip() {
        fun voicePathOf(step: OnboardingStep) = onboardingBeatFor(step, role, goal).voiceAssetPath
        assertEquals(KivoAudioPaths.ONBOARDING_WELCOME, voicePathOf(OnboardingStep.WELCOME))
        assertEquals(KivoAudioPaths.ONBOARDING_REALITY_CHECK, voicePathOf(OnboardingStep.REALITY_CHECK))
        assertEquals(KivoAudioPaths.ONBOARDING_DISAPPOINTED, voicePathOf(OnboardingStep.MISSED_OPPORTUNITIES))
        assertEquals(KivoAudioPaths.ONBOARDING_EMPATHY, voicePathOf(OnboardingStep.COMFORTING_HOPE))
        assertEquals(KivoAudioPaths.ONBOARDING_EXCITED, voicePathOf(OnboardingStep.EXCITED_PATHWAY))
        assertEquals(KivoAudioPaths.ONBOARDING_EXCITED, voicePathOf(OnboardingStep.MEET_FUTURE_YOU))
        assertEquals(KivoAudioPaths.ONBOARDING_COMMIT, voicePathOf(OnboardingStep.COMPLETION))

        val allVoicePaths = beats.mapNotNull { it.voiceAssetPath }.toSet()
        assertEquals(
            setOf(
                KivoAudioPaths.ONBOARDING_WELCOME,
                KivoAudioPaths.ONBOARDING_REALITY_CHECK,
                KivoAudioPaths.ONBOARDING_DISAPPOINTED,
                KivoAudioPaths.ONBOARDING_EMPATHY,
                KivoAudioPaths.ONBOARDING_EXCITED,
                KivoAudioPaths.ONBOARDING_COMMIT
            ),
            allVoicePaths
        )
    }

    @Test
    fun everyStoryVoicePillHasALabelAndAPlayableSource() {
        beats.forEach { beat ->
            if (beat.showsVoicePill) {
                assertNotNull(beat.voiceLabel)
                assertTrue(beat.hasVoice)
            }
            if (!beat.voiceLabel.isNullOrBlank()) {
                assertTrue("${beat.id} labels must be backed by a bundled clip", beat.hasVoice)
            }
            if (!beat.voiceAssetPath.isNullOrBlank()) {
                assertTrue("${beat.id} clip path must be registered in the voice catalog", beat.hasVoice)
            }
        }
    }

    @Test
    fun extendedMoodsRemainAtTheEndOfTheEnum() {
        val moods = CompanionMood.entries
        assertEquals(CompanionMood.SERIOUS, moods[moods.size - 2])
        assertEquals(CompanionMood.DISAPPOINTED, moods[moods.size - 1])
        assertEquals(moods.size, moods.map { it.defaultContentDescription() }.toSet().size)
    }
}
