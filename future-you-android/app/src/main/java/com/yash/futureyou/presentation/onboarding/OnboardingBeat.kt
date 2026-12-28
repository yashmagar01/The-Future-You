package com.yash.futureyou.presentation.onboarding

import androidx.compose.ui.graphics.Color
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
 * truth for the companion's mood, the subtle halo accent tint, and the optional narration clip.
 *
 * @property id stable identifier (matches the onboarding step id in snake_case)
 * @property title short headline / narration title for the beat
 * @property body narration copy for the beat (equals the voice-over script)
 * @property mood Noor's expression for this beat
 * @property accentTone subtle theme accent (emerald / amber / slate)
 * @property voiceAssetPath optional compressed clip under `assets/audio/onboarding/`
 *   (mono Ogg/Opus or low-bitrate MP3). Missing files are treated as silent no-ops.
 * @property voiceLabel optional short label shown on the "Tap to hear" pill
 * @property fallbackSpeech optional on-demand text-to-speech fallback used only while no clip
 *   exists and the user explicitly taps to listen
 */
data class OnboardingBeat(
    val id: String,
    val title: String,
    val body: String,
    val mood: CompanionMood,
    val accentTone: OnboardingBeatAccent = OnboardingBeatAccent.EMERALD,
    val voiceAssetPath: String? = null,
    val voiceLabel: String? = null,
    val fallbackSpeech: String? = null
) {
    /** True when this beat can be heard (bundled clip and/or on-demand TTS fallback). */
    val hasVoice: Boolean
        get() = !voiceAssetPath.isNullOrBlank() || !fallbackSpeech.isNullOrBlank()

    /** True when the UI should offer the inline voice pill. */
    val showsVoicePill: Boolean
        get() = !voiceLabel.isNullOrBlank() && hasVoice
}

/** Directory (under `assets/`) where compressed onboarding voice clips live. */
internal const val ONBOARDING_AUDIO_DIR = "audio/onboarding"
private const val AUDIO_PREFIX = "$ONBOARDING_AUDIO_DIR/"

/** Maps an [OnboardingBeatAccent] to an existing theme token (no hardcoded colors). */
internal fun OnboardingBeatAccent.resolveColor(palette: ExtendedColors): Color = when (this) {
    OnboardingBeatAccent.EMERALD -> palette.brandPrimary
    OnboardingBeatAccent.AMBER -> palette.warning
    OnboardingBeatAccent.SLATE -> palette.info
}

/**
 * Builds the full onboarding beat list in [OnboardingStep] declaration order.
 * The five emotional story beats reuse the exact [EmotionalScripts] copy so UI and voice match.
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
            voiceAssetPath = "${AUDIO_PREFIX}01-welcome.ogg",
            voiceLabel = "Warm welcome",
            fallbackSpeech = "Welcome to The Future You. Let's take about a minute to shape a plan that sounds like you."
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
            body = "Pick the outcome that matters most right now. Noor will shape your plan around it.",
            mood = CompanionMood.THINKING,
            accentTone = OnboardingBeatAccent.EMERALD
        ),
        OnboardingBeat(
            id = "reality_check",
            title = "An honest reality check",
            body = realityCheck,
            mood = CompanionMood.SERIOUS,
            accentTone = OnboardingBeatAccent.AMBER,
            voiceAssetPath = "${AUDIO_PREFIX}02-reality-check.ogg",
            voiceLabel = "Calm, honest voice",
            fallbackSpeech = realityCheck
        ),
        OnboardingBeat(
            id = "missed_opportunities",
            title = "The cost of silence",
            body = EmotionalScripts.MISSED_OPPORTUNITIES,
            mood = CompanionMood.DISAPPOINTED,
            accentTone = OnboardingBeatAccent.SLATE,
            voiceAssetPath = "${AUDIO_PREFIX}03-cost-of-silence.ogg",
            voiceLabel = "Empathetic voice",
            fallbackSpeech = EmotionalScripts.MISSED_OPPORTUNITIES
        ),
        OnboardingBeat(
            id = "comforting_hope",
            title = "It's not your fault",
            body = EmotionalScripts.COMFORTING_HOPE,
            mood = CompanionMood.EMPATHETIC,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = "${AUDIO_PREFIX}04-not-your-fault.ogg",
            voiceLabel = "Warm, comforting voice",
            fallbackSpeech = EmotionalScripts.COMFORTING_HOPE
        ),
        OnboardingBeat(
            id = "excited_pathway",
            title = "Imagine stepping up",
            body = excitedPathway,
            mood = CompanionMood.CELEBRATING,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = "${AUDIO_PREFIX}05-imagine.ogg",
            voiceLabel = "Excited & motivational",
            fallbackSpeech = excitedPathway
        ),
        OnboardingBeat(
            id = "meet_future_you",
            title = "Meet The Future You",
            body = EmotionalScripts.MEET_FUTURE_YOU,
            mood = CompanionMood.ENCOURAGING,
            accentTone = OnboardingBeatAccent.EMERALD,
            voiceAssetPath = "${AUDIO_PREFIX}06-meet-future-you.ogg",
            voiceLabel = "Warm welcome voice",
            fallbackSpeech = EmotionalScripts.MEET_FUTURE_YOU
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
            title = "How should Noor sound with you?",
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
            voiceAssetPath = "${AUDIO_PREFIX}07-your-plan.ogg"
        )
    )
}

/** Returns the beat bound to [step] (list order == [OnboardingStep] declaration order). */
internal fun onboardingBeatFor(step: OnboardingStep, roleLabel: String, goalLabel: String): OnboardingBeat =
    onboardingBeats(roleLabel, goalLabel)[step.ordinal]
