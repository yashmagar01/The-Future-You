package com.yash.futureyou.presentation.onboarding

import androidx.compose.ui.graphics.Color
import com.yash.futureyou.audio.KivoAudioPaths
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.designsystem.ExtendedColors

/**
 * Accent tint for an onboarding beat. Each tone maps to an existing design-system token so the
 * shared companion stage and voice UI can shift emotional temperature without hardcoded colors.
 */
enum class OnboardingBeatAccent {
    EMERALD,
    AMBER,
    SLATE
}

/**
 * One expressive moment of the onboarding story.
 *
 * The existing rich slide composables render the visual layout; the beat is the single source of
 * truth for the companion's mood, the subtle halo accent tint, and the narrated clip.
 *
 * @property id stable identifier (matches the onboarding step id in snake_case)
 * @property title short headline / narration title for the beat
 * @property body narration copy for the beat
 * @property mood Kivo's expression for this beat
 * @property accentTone subtle theme accent (emerald / amber / slate)
 * @property voiceAssetPath bundled mono clip under `assets/audio/onboarding/`.
 *   Missing files are treated as silent no-ops — there is never a TTS fallback.
 * @property voiceLabel optional short label shown on the "Tap to hear" pill
 */
data class OnboardingBeat(
    val id: String,
    val title: String,
    val body: String,
    val mood: CompanionMood,
    val accentTone: OnboardingBeatAccent = OnboardingBeatAccent.EMERALD,
    val voiceAssetPath: String? = null,
    val voiceLabel: String? = null
) {
    /** True when this beat is mapped to a bundled clip (missing assets simply fail silently). */
    val hasVoice: Boolean
        get() = !voiceAssetPath.isNullOrBlank()

    /** True when the UI should offer the inline voice pill. */
    val showsVoicePill: Boolean
        get() = !voiceLabel.isNullOrBlank() && hasVoice
}

/** Directory (under `assets/`) where compressed onboarding voice clips live. */
internal const val ONBOARDING_AUDIO_DIR = KivoAudioPaths.ONBOARDING_DIR

/** Maps an [OnboardingBeatAccent] to an existing theme token (no hardcoded colors). */
internal fun OnboardingBeatAccent.resolveColor(palette: ExtendedColors): Color = when (this) {
    OnboardingBeatAccent.EMERALD -> palette.brandPrimary
    OnboardingBeatAccent.AMBER -> palette.warning
    OnboardingBeatAccent.SLATE -> palette.info
}

/**
 * Builds the full onboarding beat list in [OnboardingStep] declaration order.
 * Emotional beats use the bundled Kivo voice clips listed in `docs/KIVO_AUDIO_SCRIPT.md`.
 */
internal fun onboardingBeats(roleLabel: String, goalLabel: String): List<OnboardingBeat> {
    val realityCheck = EmotionalScripts.realityCheck(roleLabel, goalLabel)
    val excitedPathway = EmotionalScripts.excitedPathway(goalLabel)
    return listOf(
        OnboardingBeat(
            id = "welcome",
            title = "Welcome to The Future You",
            body = "Your ideas deserve a voice that people actually remember. Let's build a plan around you — privately and at your pace.",
            mood = CompanionMood.WELCOMING,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_WELCOME,
            voiceLabel = "Warm welcome"
        ),
        OnboardingBeat(
            id = "role",
            title = "Where are you speaking from?",
            body = "Choose the role that best matches your everyday stage, so every practice feels relevant.",
            mood = CompanionMood.LISTENING,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "goal",
            title = "What do you want to grow?",
            body = "Pick the outcome that matters most right now. Kivo will shape your plan around it.",
            mood = CompanionMood.THINKING,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "reality_check",
            title = "An honest reality check",
            body = realityCheck,
            mood = CompanionMood.SERIOUS,
            accentTone = OnboardingBeatAccent.AMBER,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_REALITY_CHECK,
            voiceLabel = "Calm, honest voice"
        ),
        OnboardingBeat(
            id = "missed_opportunities",
            title = "The cost of silence",
            body = EmotionalScripts.MISSED_OPPORTUNITIES,
            mood = CompanionMood.DISAPPOINTED,
            accentTone = OnboardingBeatAccent.SLATE,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_DISAPPOINTED,
            voiceLabel = "Disappointed wake-up call"
        ),
        OnboardingBeat(
            id = "comforting_hope",
            title = "It's not your fault",
            body = EmotionalScripts.COMFORTING_HOPE,
            mood = CompanionMood.EMPATHETIC,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_EMPATHY,
            voiceLabel = "Warm, comforting voice"
        ),
        OnboardingBeat(
            id = "excited_pathway",
            title = "Imagine stepping up",
            body = excitedPathway,
            mood = CompanionMood.CELEBRATING,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_EXCITED,
            voiceLabel = "Excited & motivational"
        ),
        OnboardingBeat(
            id = "meet_future_you",
            title = "Meet The Future You",
            body = EmotionalScripts.MEET_FUTURE_YOU,
            mood = CompanionMood.ENCOURAGING,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_EXCITED,
            voiceLabel = "Excited & motivational"
        ),
        OnboardingBeat(
            id = "topics",
            title = "What do you want to speak about?",
            body = "Pick two to four topics you care about. Your missions and lessons will meet you there.",
            mood = CompanionMood.THINKING,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "style",
            title = "How should Kivo sound with you?",
            body = "Choose the coaching voice that helps you feel steady and understood.",
            mood = CompanionMood.LISTENING,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "comfort",
            title = "How much push feels right?",
            body = "Pick the pace of feedback that stretches you without overwhelming you.",
            mood = CompanionMood.EMPATHETIC,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "languages",
            title = "Which languages do you speak?",
            body = "Select every language you want to practise in.",
            mood = CompanionMood.LISTENING,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "length",
            title = "How long should a daily session be?",
            body = "Even a few honest minutes a day can change how people hear you.",
            mood = CompanionMood.THOUGHTFUL,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "completion",
            title = "Your plan is ready",
            body = "Your private practice space is set up around your role, goal and daily habit. Let's begin.",
            mood = CompanionMood.CELEBRATING,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = KivoAudioPaths.ONBOARDING_COMMIT,
            voiceLabel = "Excited commitment"
        )
    )
}

/** Returns the beat bound to [step] (list order == [OnboardingStep] declaration order). */
internal fun onboardingBeatFor(step: OnboardingStep, roleLabel: String, goalLabel: String): OnboardingBeat =
    onboardingBeats(roleLabel, goalLabel)[step.ordinal]
