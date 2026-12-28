package com.yash.futureyou.presentation.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.remote.GoogleCredentialOutcome
import com.yash.futureyou.data.remote.GoogleCredentialSignInManager
import com.yash.futureyou.presentation.auth.GoogleSignInButton
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

/**
 * Single-focus onboarding (~60–90 seconds total):
 * Strictly ONE question per screen — zero stacked hidden questions below the fold.
 * Personalizes Renuka's emotional story arc with the user's chosen role and goal
 * (inspired by Regain's personal-mirror pacing), then finishes with a clear promise plan.
 */
enum class OnboardingStep {
    WELCOME,
    ROLE,
    GOAL,
    REALITY_CHECK,
    MISSED_OPPORTUNITIES,
    COMFORTING_HOPE,
    EXCITED_PATHWAY,
    MEET_FUTURE_YOU,
    TOPICS,
    STYLE,
    COMFORT,
    LANGUAGES,
    LENGTH,
    COMPLETION
}

private fun isStepValid(step: OnboardingStep, viewModel: OnboardingViewModel): Boolean = when (step) {
    OnboardingStep.ROLE -> viewModel.role.isNotBlank()
    OnboardingStep.GOAL -> viewModel.primaryGoal.isNotBlank()
    OnboardingStep.TOPICS -> viewModel.selectedTopics.size in 2..4
    OnboardingStep.STYLE -> viewModel.speakingStyle.isNotBlank()
    OnboardingStep.COMFORT -> viewModel.comfortLevel.isNotBlank()
    OnboardingStep.LANGUAGES -> viewModel.languages.isNotEmpty()
    else -> true
}

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var voiceMuted by rememberSaveable { mutableStateOf(false) }
    var selectedPainPoints by remember { mutableStateOf(setOf("Stayed silent", "Doubted yourself")) }
    val voicePlayer = rememberOnboardingVoicePlayer()

    val sessionState by profileViewModel.sessionState.collectAsStateWithLifecycle()
    val isGoogleSigningIn by profileViewModel.isGoogleSigningIn.collectAsStateWithLifecycle()
    val authMessage by profileViewModel.authMessage.collectAsStateWithLifecycle()

    val steps = OnboardingStep.entries
    val activeStep = steps[currentStep]
    val canAdvance = isStepValid(activeStep, viewModel)

    val isStoryStep = activeStep in setOf(
        OnboardingStep.REALITY_CHECK,
        OnboardingStep.MISSED_OPPORTUNITIES,
        OnboardingStep.COMFORTING_HOPE,
        OnboardingStep.EXCITED_PATHWAY,
        OnboardingStep.MEET_FUTURE_YOU
    )

    // One beat catalog drives Noor's mood, stage accent and narration for every slide.
    val rolePhrase = friendlyRolePhrase(viewModel.role)
    val goalPhrase = friendlyGoalPhrase(viewModel.primaryGoal)
    val beats = remember(rolePhrase, goalPhrase) { onboardingBeats(rolePhrase, goalPhrase) }
    val activeBeat = beats[currentStep.coerceIn(beats.indices)]
    val isCompactCompanion = activeStep !in setOf(
        OnboardingStep.WELCOME,
        OnboardingStep.REALITY_CHECK,
        OnboardingStep.MISSED_OPPORTUNITIES,
        OnboardingStep.COMFORTING_HOPE,
        OnboardingStep.EXCITED_PATHWAY,
        OnboardingStep.MEET_FUTURE_YOU,
        OnboardingStep.COMPLETION
    )

    val scrollState = rememberScrollState()
    LaunchedEffect(currentStep) {
        scrollState.scrollTo(0)
        voicePlayer.onBeatChanged(activeBeat, muted = voiceMuted)
    }

    val startMandatoryGoogleSignIn: () -> Unit = {
        scope.launch {
            profileViewModel.setGoogleSigningIn(true)
            when (val outcome = GoogleCredentialSignInManager.requestGoogleIdToken(context)) {
                is GoogleCredentialOutcome.Success -> {
                    profileViewModel.completeGoogleSignIn(
                        idToken = outcome.idToken,
                        rawNonce = outcome.rawNonce,
                        fallbackDisplayName = outcome.displayName,
                        fallbackAvatarUrl = outcome.avatarUrl,
                        onSuccess = onComplete
                    )
                }
                GoogleCredentialOutcome.Cancelled -> {
                    profileViewModel.reportGoogleOutcomeMessage("Google sign-in is required to continue.")
                }
                is GoogleCredentialOutcome.NotConfigured -> {
                    profileViewModel.reportGoogleOutcomeMessage(outcome.message)
                }
                is GoogleCredentialOutcome.Failure -> {
                    profileViewModel.reportGoogleOutcomeMessage(outcome.message)
                }
            }
        }
    }

    val toggleVoiceForCurrentStep: () -> Unit = {
        if (voicePlayer.isSpeaking) {
            voicePlayer.stop()
        } else {
            // An explicit tap on the voice pill always opts back in to audio.
            if (voiceMuted) voiceMuted = false
            val path = activeBeat.voiceAssetPath
            val startedAsset = !path.isNullOrBlank() && voicePlayer.playAsset(path)
            if (!startedAsset) {
                // Until real clips are dropped into assets/audio/onboarding, read the script on demand.
                voicePlayer.speakFallback(
                    text = activeBeat.fallbackSpeech ?: activeBeat.body,
                    mood = activeBeat.mood
                )
            }
        }
    }

    val toggleMute: () -> Unit = {
        val nextMuted = !voiceMuted
        voiceMuted = nextMuted
        if (nextMuted) {
            voicePlayer.stop()
        } else {
            voicePlayer.onBeatChanged(activeBeat, muted = false)
        }
    }

    val progress by animateFloatAsState(
        targetValue = (currentStep + 1f) / steps.size,
        animationSpec = tween(durationMillis = 360, easing = MotionTokens.easeEmphasized),
        label = "onboarding_progress"
    )

    val validationHint = validationHintFor(activeStep, viewModel)

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar: Back + Continuous Progress Track + Step Count (+ Skip on story screens)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.smPlus),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
            ) {
                if (currentStep > 0) {
                    FutureYouIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Previous step",
                        onClick = { currentStep-- },
                        size = 42.dp
                    )
                } else {
                    Spacer(Modifier.size(42.dp))
                }

                if (activeStep != OnboardingStep.WELCOME) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .clip(AppShapes.Pill)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }

                    Text(
                        text = "$currentStep/${steps.lastIndex}",
                        style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.mutedText
                    )

                    if (isStoryStep) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(AppShapes.Pill)
                                .clickable { currentStep = OnboardingStep.TOPICS.ordinal }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (activeBeat.hasVoice) {
                    FutureYouIconButton(
                        icon = if (voiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (voiceMuted) "Unmute Noor's voice" else "Mute Noor's voice",
                        onClick = toggleMute,
                        size = 36.dp
                    )
                }
            }

            // One shared Noor stage that stays mounted across every onboarding slide.
            OnboardingCompanionStage(
                beat = activeBeat,
                audioLevel = voicePlayer.audioLevel,
                compact = isCompactCompanion
            )

            // Animated Step Body (strictly one focus per screen, follows system theme)
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(MotionTokens.cardTransitionMs, easing = MotionTokens.easeEmphasized)) { w ->
                        if (forward) w / 4 else -w / 4
                    } + fadeIn(tween(220))) togetherWith (
                        slideOutHorizontally(tween(200)) { w ->
                            if (forward) -w / 6 else w / 6
                        } + fadeOut(tween(150))
                        )
                },
                label = "onboarding_step",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { stepIndex ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScrollbar(
                            scrollState = scrollState,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                        )
                        .verticalScroll(scrollState)
                        .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.sm)
                ) {
                    when (steps[stepIndex]) {
                        OnboardingStep.WELCOME -> SplashOnboardingStep()
                        OnboardingStep.ROLE -> RoleStep(viewModel)
                        OnboardingStep.GOAL -> GoalStep(viewModel)
                        OnboardingStep.REALITY_CHECK -> RealityCheckStep(
                            role = viewModel.role,
                            goal = viewModel.primaryGoal,
                            isSpeaking = voicePlayer.isSpeaking,
                            voiceMuted = voiceMuted,
                            onToggleSpeak = toggleVoiceForCurrentStep
                        )
                        OnboardingStep.MISSED_OPPORTUNITIES -> MissedOpportunitiesStep(
                            selectedMoments = selectedPainPoints,
                            onToggleMoment = { title ->
                                selectedPainPoints = if (title in selectedPainPoints) {
                                    selectedPainPoints - title
                                } else {
                                    selectedPainPoints + title
                                }
                            },
                            isSpeaking = voicePlayer.isSpeaking,
                            voiceMuted = voiceMuted,
                            onToggleSpeak = toggleVoiceForCurrentStep
                        )
                        OnboardingStep.COMFORTING_HOPE -> ComfortingHopeStep(
                            isSpeaking = voicePlayer.isSpeaking,
                            voiceMuted = voiceMuted,
                            onToggleSpeak = toggleVoiceForCurrentStep
                        )
                        OnboardingStep.EXCITED_PATHWAY -> ExcitedPathwayStep(
                            goal = viewModel.primaryGoal,
                            isSpeaking = voicePlayer.isSpeaking,
                            voiceMuted = voiceMuted,
                            onToggleSpeak = toggleVoiceForCurrentStep
                        )
                        OnboardingStep.MEET_FUTURE_YOU -> MeetFutureYouStep(
                            isSpeaking = voicePlayer.isSpeaking,
                            voiceMuted = voiceMuted,
                            onToggleSpeak = toggleVoiceForCurrentStep
                        )
                        OnboardingStep.TOPICS -> TopicsStep(viewModel)
                        OnboardingStep.STYLE -> StyleStep(viewModel)
                        OnboardingStep.COMFORT -> ComfortStep(viewModel)
                        OnboardingStep.LANGUAGES -> LanguagesStep(viewModel)
                        OnboardingStep.LENGTH -> LengthStep(viewModel)
                        OnboardingStep.COMPLETION -> CompletionStep(
                            viewModel = viewModel,
                            isSignedIn = sessionState.isSignedIn,
                            signedInEmail = sessionState.email,
                            authMessage = authMessage
                        )
                    }
                    Spacer(Modifier.height(AppSpacing.lg))
                }
            }

            // Fixed Bottom Action Bar (mandatory Google Sign-In on final screen if not signed in)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.smPlus),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (validationHint != null) {
                        val ready = validationHint.first
                        val text = validationHint.second
                        Surface(
                            shape = AppShapes.OptionRow,
                            color = if (ready) palette.successContainer else palette.warningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = if (ready) palette.success else palette.warning,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (ready) palette.onSuccessContainer else palette.onWarningContainer
                                )
                            }
                        }
                    }

                    if (activeStep == OnboardingStep.COMPLETION && !sessionState.isSignedIn) {
                        Text(
                            text = "Sign in with Google to save your plan and continue.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.mutedText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        GoogleSignInButton(
                            isLoading = isGoogleSigningIn,
                            enabled = !isGoogleSigningIn,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                voicePlayer.stop()
                                startMandatoryGoogleSignIn()
                            }
                        )
                    } else {
                        val ctaLabel = when (activeStep) {
                            OnboardingStep.WELCOME -> "Begin my journey"
                            OnboardingStep.REALITY_CHECK -> "Let's be honest"
                            OnboardingStep.MISSED_OPPORTUNITIES -> "That ends today"
                            OnboardingStep.COMFORTING_HOPE -> "I see it now"
                            OnboardingStep.EXCITED_PATHWAY -> "I'm ready"
                            OnboardingStep.MEET_FUTURE_YOU -> "Build my plan"
                            OnboardingStep.COMPLETION -> "Enter The Future You"
                            else -> "Continue"
                        }

                        FutureYouPrimaryButton(
                            text = ctaLabel,
                            enabled = canAdvance,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                voicePlayer.stop()
                                if (currentStep < steps.lastIndex) {
                                    currentStep++
                                } else if (sessionState.isSignedIn) {
                                    onComplete()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun validationHintFor(step: OnboardingStep, viewModel: OnboardingViewModel): Pair<Boolean, String>? =
    when (step) {
        OnboardingStep.TOPICS -> {
            val count = viewModel.selectedTopics.size
            when {
                count == 0 -> false to "Pick at least 2 topics to continue (0 selected)."
                count == 1 -> false to "Pick 1 more topic to continue (1 of 2 minimum)."
                else -> true to "$count topic${if (count == 1) "" else "s"} selected — tap Continue."
            }
        }
        OnboardingStep.LANGUAGES -> {
            val done = viewModel.languages.isNotEmpty()
            if (done) null else false to "Choose at least 1 language to continue."
        }
        else -> null
    }

// =============================================================================
// SINGLE-QUESTION STEPS (1 tap → green Continue immediately!)
// =============================================================================

@Composable
private fun RoleStep(viewModel: OnboardingViewModel) {
    val roles = listOf(
        "Student (school/college)",
        "Job seeker",
        "Competitive exam aspirant",
        "Public speaker / Presenter",
        "Content creator (YouTuber/vlogger)",
        "Professional (manager/sales)",
        "Personal development / journaler",
        "Other"
    )
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("First, tell me who you are so this feels built for you.")
        Text(
            text = "What describes you best?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        SingleSelectCardGroup(
            options = roles,
            selectedIndex = roles.indexOf(viewModel.role),
            onSelect = { idx -> viewModel.role = roles[idx] }
        )
    }
}

@Composable
private fun GoalStep(viewModel: OnboardingViewModel) {
    val goals = listOf(
        "Build confidence",
        "Improve clarity/pronunciation",
        "Ace interviews",
        "Prepare presentations",
        "Improve storytelling",
        "Daily journaling",
        "Reduce nervousness",
        "Other"
    )
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Got it. Now pick the one win that would change the most for you.")
        Text(
            text = "What's your primary goal?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        SingleSelectCardGroup(
            options = goals,
            selectedIndex = goals.indexOf(viewModel.primaryGoal),
            onSelect = { idx -> viewModel.primaryGoal = goals[idx] }
        )
    }
}

@Composable
private fun TopicsStep(viewModel: OnboardingViewModel) {
    val topics = listOf(
        "Daily life / personal story",
        "Course / class topic",
        "Technical / project explanation",
        "Mock interview (HR)",
        "Mock technical interview",
        "Current affairs / opinion",
        "Elevator pitch / career summary",
        "Motivational / storytelling",
        "Product demo / sales pitch",
        "Random impromptu",
        "Custom topic"
    )
    val count = viewModel.selectedTopics.size
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Pick 2 to 4 real-life topics you want to practice speaking about.")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Practice topics",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = AppShapes.Pill,
                color = if (count in 2..4) FutureYouThemeTokens.colors.successContainer else MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = "$count / 4 picked",
                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                    color = if (count in 2..4) FutureYouThemeTokens.colors.onSuccessContainer else FutureYouThemeTokens.colors.mutedText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        MultiSelectCardGroup(
            options = topics,
            selectedIndices = topics.indices.filter { topics[it] in viewModel.selectedTopics }.toSet(),
            onSelect = { idx -> viewModel.toggleTopic(topics[idx]) }
        )
    }
}

@Composable
private fun StyleStep(viewModel: OnboardingViewModel) {
    val styles = listOf(
        "Casual chat",
        "Clear & formal",
        "Warm & friendly",
        "Assertive & concise",
        "Storytelling / emotive"
    )
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("What kind of speaker do you want people to experience?")
        Text(
            text = "How do you want to sound?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        SingleSelectCardGroup(
            options = styles,
            selectedIndex = styles.indexOf(viewModel.speakingStyle),
            onSelect = { idx -> viewModel.speakingStyle = styles[idx] }
        )
    }
}

@Composable
private fun ComfortStep(viewModel: OnboardingViewModel) {
    val comfortLevels = listOf(
        "Very comfortable",
        "Somewhat comfortable",
        "Shy / anxious"
    )
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Be honest — there's zero judgment here. This sets your starting pace.")
        Text(
            text = "How comfortable are you speaking?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        SingleSelectCardGroup(
            options = comfortLevels,
            selectedIndex = comfortLevels.indexOf(viewModel.comfortLevel),
            onSelect = { idx -> viewModel.comfortLevel = comfortLevels[idx] }
        )
    }
}

@Composable
private fun LanguagesStep(viewModel: OnboardingViewModel) {
    val langs = listOf("English", "Hindi", "Marathi", "Other")
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Which languages do you want to practice speaking in?")
        Text(
            text = "Languages you speak",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        MultiSelectCardGroup(
            options = langs,
            selectedIndices = langs.indices.filter { langs[it] in viewModel.languages }.toSet(),
            onSelect = { idx -> viewModel.toggleLanguage(langs[idx]) }
        )
    }
}

@Composable
private fun LengthStep(viewModel: OnboardingViewModel) {
    val lengths = listOf(1, 2, 3, 5)
    val lengthLabels = listOf(
        "1 minute a day · Quick confidence spark",
        "2 minutes a day · Recommended habit",
        "3 minutes a day · Steady builder",
        "5+ minutes a day · Deep mastery"
    )
    val monthlyMins = viewModel.preferredLength * 30
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Last step! Even small daily takes compound into real confidence.")
        Text(
            text = "Choose your daily speaking habit",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        SingleSelectCardGroup(
            options = lengthLabels,
            selectedIndex = lengths.indexOf(viewModel.preferredLength),
            onSelect = { idx -> viewModel.preferredLength = lengths[idx] }
        )
        Surface(
            shape = AppShapes.Card,
            color = FutureYouThemeTokens.colors.selectedCardFill,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "That's $monthlyMins minutes of real speaking practice every month.",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

// =============================================================================
// HEART-PLANTING FINALE — PERSONAL PLAN & PROMISE
// =============================================================================
@Composable
private fun CompletionStep(
    viewModel: OnboardingViewModel,
    isSignedIn: Boolean,
    signedInEmail: String?,
    authMessage: String?
) {
    val palette = FutureYouThemeTokens.colors
    val rolePhrase = friendlyRolePhrase(viewModel.role)
    val goal = viewModel.primaryGoal.ifBlank { "stronger speaking confidence" }
    val mins = viewModel.preferredLength
    val monthlyMins = mins * 30

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Text(
            text = "Your plan is ready.",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Built for a $rolePhrase ready to ${friendlyGoalPhrase(goal)}.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )
        AnimatedCard(
            containerColor = palette.selectedCardFill,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
            shape = AppShapes.CardHero
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryLine("Primary goal", goal)
                SummaryLine("Voice style", viewModel.speakingStyle.ifBlank { "Adaptive" })
                SummaryLine("Languages", viewModel.languages.joinToString(", ").ifBlank { "English" })
                SummaryLine("Daily habit", "$mins min/day ($monthlyMins min/month)")
                SummaryLine("Topics", "${viewModel.selectedTopics.size} chosen")
            }
        }
        if (isSignedIn) {
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.successContainer,
                border = BorderStroke(1.dp, palette.success.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (!signedInEmail.isNullOrBlank()) {
                            "Signed in as $signedInEmail"
                        } else {
                            "Google account connected"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onSuccessContainer
                    )
                }
            }
        }
        if (!authMessage.isNullOrBlank() && !isSignedIn) {
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.destructiveContainer,
                border = BorderStroke(1.dp, palette.destructive.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = palette.destructive,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = authMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.destructive
                    )
                }
            }
        }
        Surface(
            shape = AppShapes.OptionRow,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "“Don't wait to feel confident to speak. Practice in private, hear yourself grow, and confidence will follow.”",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = palette.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = FutureYouThemeTokens.colors.mutedText)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CoachPromptBubble(text: String) {
    val palette = FutureYouThemeTokens.colors
    // The shared stage above already shows Noor; this card carries her prompt in text form.
    AnimatedCard(
        shape = AppShapes.SpeechBubble,
        containerColor = palette.selectedCardFill,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

// =============================================================================
// SHARED NOOR STAGE — one mounted companion for every onboarding slide
// =============================================================================

@Composable
private fun OnboardingCompanionStage(
    beat: OnboardingBeat,
    audioLevel: State<Float>,
    compact: Boolean
) {
    val palette = FutureYouThemeTokens.colors
    val accent by animateColorAsState(
        targetValue = beat.accentTone.resolveColor(palette),
        animationSpec = tween(durationMillis = MotionTokens.cardTransitionMs, easing = MotionTokens.easeEmphasized),
        label = "noor_stage_accent"
    )
    val companionSize by animateDpAsState(
        targetValue = if (compact) 64.dp else 112.dp,
        animationSpec = tween(durationMillis = MotionTokens.cardTransitionMs, easing = MotionTokens.easeEmphasized),
        label = "noor_stage_size"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.xs)
            .drawBehind {
                // Soft mood-tinted halo; one gradient, no extra layout nodes.
                val radius = size.minDimension * 0.9f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.20f), Color.Transparent),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            },
        contentAlignment = Alignment.Center
    ) {
        CompanionCharacterWithAudio(
            mood = beat.mood,
            size = companionSize,
            audioLevel = audioLevel
        )
    }
}

/**
 * Isolates reads of the 30 Hz speaking pulse to this tiny wrapper so the rest of the onboarding
 * screen does not recompose while Noor talks.
 */
@Composable
private fun CompanionCharacterWithAudio(
    mood: CompanionMood,
    size: Dp,
    audioLevel: State<Float>
) {
    CompanionCharacter(
        mood = mood,
        size = size,
        audioLevel = audioLevel.value
    )
}

@Composable
fun SingleSelectCardGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            AnimatedCard(
                selected = isSelected,
                shape = AppShapes.OptionRow,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(index)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = CircleShape
                            )
                            .border(
                                width = if (isSelected) 0.dp else 1.5.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MultiSelectCardGroup(
    options: List<String>,
    selectedIndices: Set<Int>,
    onSelect: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        options.forEachIndexed { index, option ->
            val isSelected = index in selectedIndices
            AnimatedCard(
                selected = isSelected,
                shape = AppShapes.OptionRow,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(index)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(7.dp)
                            )
                            .border(
                                width = if (isSelected) 0.dp else 1.5.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(7.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.verticalScrollbar(
    scrollState: ScrollState,
    color: Color,
    trackColor: Color,
    width: Dp = 4.dp
): Modifier = drawWithContent {
    drawContent()
    val viewportHeight = size.height
    val maxScroll = scrollState.maxValue.toFloat()
    if (maxScroll > 0f && viewportHeight > 0f) {
        val totalContentHeight = viewportHeight + maxScroll
        val thumbHeight = (viewportHeight / totalContentHeight * viewportHeight)
            .coerceAtLeast(36.dp.toPx())
            .coerceAtMost(viewportHeight)
        val scrollFraction = (scrollState.value / maxScroll).coerceIn(0f, 1f)
        val thumbTop = scrollFraction * (viewportHeight - thumbHeight)
        val barWidthPx = width.toPx()
        val barLeft = size.width - barWidthPx - 3.dp.toPx()

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(barLeft, 8.dp.toPx()),
            size = Size(barWidthPx, (viewportHeight - 16.dp.toPx()).coerceAtLeast(0f)),
            cornerRadius = CornerRadius(barWidthPx, barWidthPx)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(barLeft, thumbTop),
            size = Size(barWidthPx, thumbHeight),
            cornerRadius = CornerRadius(barWidthPx, barWidthPx)
        )
    }
}
