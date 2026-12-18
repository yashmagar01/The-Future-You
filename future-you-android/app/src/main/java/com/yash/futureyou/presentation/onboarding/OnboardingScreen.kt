package com.yash.futureyou.presentation.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouWordmark
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel

enum class OnboardingStep {
    WELCOME, ROLE_GOAL, TOPICS, STYLE, LANGUAGES, COMPLETION
}

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var currentStep by remember { mutableIntStateOf(0) }
    val steps = OnboardingStep.entries
    val canAdvance = viewModel.isStepValid(currentStep)

    val progress by animateFloatAsState(
        targetValue = (currentStep + 1f) / steps.size,
        animationSpec = tween(durationMillis = 360, easing = MotionTokens.easeEmphasized),
        label = "onboarding_progress"
    )

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar with Back + Progress Track + Step Count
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
                    text = "${currentStep + 1}/${steps.size}",
                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.mutedText,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }

            // Animated Step Body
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
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.sm)
                ) {
                    when (steps[stepIndex]) {
                        OnboardingStep.WELCOME -> WelcomeStep()
                        OnboardingStep.ROLE_GOAL -> RoleGoalStep(viewModel)
                        OnboardingStep.TOPICS -> TopicsStep(viewModel)
                        OnboardingStep.STYLE -> StyleStep(viewModel)
                        OnboardingStep.LANGUAGES -> LanguagesStep(viewModel)
                        OnboardingStep.COMPLETION -> CompletionStep(viewModel)
                    }
                    Spacer(Modifier.height(AppSpacing.lg))
                }
            }

            // Fixed Bottom Action Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md)
            ) {
                FutureYouPrimaryButton(
                    text = when {
                        currentStep == 0 -> "Get started"
                        currentStep < steps.lastIndex -> "Continue"
                        else -> "Enter The Future You"
                    },
                    enabled = canAdvance,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (currentStep < steps.lastIndex) {
                            currentStep++
                        } else {
                            onComplete()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    val palette = FutureYouThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        FutureYouWordmark(fontSize = 25.sp)
        CompanionCharacter(
            mood = CompanionMood.WELCOMING,
            size = 104.dp
        )
        Text(
            text = "Build confidence by hearing yourself clearly.",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Private speaking practice built around real recordings, measured clarity, and calm AI coaching.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            WelcomeHighlightRow(
                icon = Icons.Rounded.GraphicEq,
                title = "Record in seconds",
                subtitle = "Guided prompts with live mic level feedback"
            )
            WelcomeHighlightRow(
                icon = Icons.Rounded.Insights,
                title = "Measured feedback",
                subtitle = "Track clarity, pacing, fillers, and tone"
            )
            WelcomeHighlightRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Personal AI Coach",
                subtitle = "Reflect on sessions and plan your next drill"
            )
        }
    }
}

@Composable
private fun WelcomeHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard(shape = AppShapes.OptionRow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.brandPrimarySoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }
        }
    }
}

@Composable
private fun RoleGoalStep(viewModel: OnboardingViewModel) {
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
        CoachPromptBubble("Tell me who you are so I can tailor your prompts.")

        Text("What describes you best?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = roles,
            selectedIndex = roles.indexOf(viewModel.role),
            onSelect = { idx -> viewModel.role = roles[idx] }
        )

        Spacer(Modifier.height(AppSpacing.xs))

        Text("What's your primary goal?", style = MaterialTheme.typography.headlineMedium)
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

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Pick 2 to 4 topics you want to practice speaking about.")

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
            Text(
                text = "${viewModel.selectedTopics.size} / 4 selected",
                style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.SemiBold),
                color = if (viewModel.selectedTopics.size in 2..4) {
                    MaterialTheme.colorScheme.primary
                } else {
                    FutureYouThemeTokens.colors.mutedText
                }
            )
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
    val comfortLevels = listOf(
        "Very comfortable",
        "Somewhat comfortable",
        "Shy / anxious"
    )
    val lengths = listOf(1, 2, 3, 5)
    val lengthLabels = listOf("1 minute", "2 minutes", "3 minutes", "5+ minutes")

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Almost there. Choose the voice style and pace that feels right.")

        Text("How do you want to sound?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = styles,
            selectedIndex = styles.indexOf(viewModel.speakingStyle),
            onSelect = { idx -> viewModel.speakingStyle = styles[idx] }
        )

        Spacer(Modifier.height(AppSpacing.xs))

        Text("How comfortable are you speaking?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = comfortLevels,
            selectedIndex = comfortLevels.indexOf(viewModel.comfortLevel),
            onSelect = { idx -> viewModel.comfortLevel = comfortLevels[idx] }
        )

        Spacer(Modifier.height(AppSpacing.xs))

        Text("Typical recording length", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = lengthLabels,
            selectedIndex = lengths.indexOf(viewModel.preferredLength),
            onSelect = { idx -> viewModel.preferredLength = lengths[idx] }
        )
    }
}

@Composable
private fun LanguagesStep(viewModel: OnboardingViewModel) {
    val langs = listOf("English", "Hindi", "Marathi", "Other")

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        CoachPromptBubble("Last question. Which languages do you speak?")

        Text("Languages you speak", style = MaterialTheme.typography.headlineMedium)
        MultiSelectCardGroup(
            options = langs,
            selectedIndices = langs.indices.filter { langs[it] in viewModel.languages }.toSet(),
            onSelect = { idx -> viewModel.toggleLanguage(langs[idx]) }
        )
    }
}

@Composable
private fun CompletionStep(viewModel: OnboardingViewModel) {
    val palette = FutureYouThemeTokens.colors
    val goal = viewModel.primaryGoal.ifBlank { "stronger speaking confidence" }
    val mins = viewModel.preferredLength

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        CompanionCharacter(
            mood = CompanionMood.CELEBRATING,
            size = 132.dp
        )
        Text(
            text = "You're all set!",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Your prompts are tuned for \"$goal\" with ${mins}-minute reflections. Ready to capture your first take.",
            style = MaterialTheme.typography.bodyLarge,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )
        AnimatedCard(
            containerColor = palette.selectedCardFill,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            shape = AppShapes.Card
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryLine("Goal", goal)
                SummaryLine("Style", viewModel.speakingStyle.ifBlank { "Adaptive" })
                SummaryLine("Languages", viewModel.languages.joinToString(", ").ifBlank { "English" })
                SummaryLine("Topics", viewModel.selectedTopics.size.toString() + " selected")
            }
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
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CoachPromptBubble(text: String) {
    val palette = FutureYouThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        CompanionCharacter(mood = CompanionMood.ENCOURAGING, size = 56.dp)
        AnimatedCard(
            shape = AppShapes.SpeechBubble,
            containerColor = palette.selectedCardFill,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
    }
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
                                color = if (isSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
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
                                color = if (isSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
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
