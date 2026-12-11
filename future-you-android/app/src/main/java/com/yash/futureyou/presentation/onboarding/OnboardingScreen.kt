package com.yash.futureyou.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.yash.futureyou.presentation.theme.GhostButton
import com.yash.futureyou.presentation.theme.PrimaryButton
import com.yash.futureyou.presentation.theme.Spacing
import com.yash.futureyou.presentation.theme.StandardCard
import com.yash.futureyou.presentation.viewmodel.OnboardingViewModel

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    var currentStep by remember { mutableIntStateOf(0) }
    val steps = OnboardingStep.entries
    val canAdvance = viewModel.isStepValid(currentStep)

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        LinearProgressIndicator(
            progress = { (currentStep + 1f) / steps.size },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screenPadding)
                .padding(top = Spacing.sm),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            when (steps[currentStep]) {
                OnboardingStep.WELCOME -> WelcomeStep()
                OnboardingStep.ROLE_GOAL -> RoleGoalStep(viewModel)
                OnboardingStep.TOPICS -> TopicsStep(viewModel)
                OnboardingStep.STYLE -> StyleStep(viewModel)
                OnboardingStep.LANGUAGES -> LanguagesStep(viewModel)
                OnboardingStep.COMPLETION -> CompletionStep()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentStep > 0) {
                GhostButton(onClick = { currentStep-- }) {
                    Text("Back", style = MaterialTheme.typography.labelLarge)
                }
            }

            if (currentStep < steps.lastIndex) {
                PrimaryButton(
                    onClick = { currentStep++ },
                    enabled = canAdvance,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Continue", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                PrimaryButton(
                    onClick = onComplete,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Get Started", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

enum class OnboardingStep {
    WELCOME, ROLE_GOAL, TOPICS, STYLE, LANGUAGES, COMPLETION
}

@Composable
fun WelcomeStep() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.screenPadding)
            .padding(top = Spacing.xxl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(60.dp))
        ) {
            Text(
                text = "🎤",
                fontSize = 52.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentSize(Alignment.Center)
            )
        }

        Spacer(Modifier.height(Spacing.xl))

        Text(
            text = "Welcome to The Future You",
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(Spacing.md))

        Text(
            text = "Practice, improve, repeat. We'll craft short prompts you can actually speak. Takes 60–90s.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun RoleGoalStep(viewModel: OnboardingViewModel) {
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text("What describes you best?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = roles,
            selectedIndex = roles.indexOf(viewModel.role),
            onSelect = { idx -> viewModel.role = roles[idx] }
        )

        Spacer(Modifier.height(Spacing.sm))

        Text("What's your primary goal?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = goals,
            selectedIndex = goals.indexOf(viewModel.primaryGoal),
            onSelect = { idx -> viewModel.primaryGoal = goals[idx] }
        )
    }
}

@Composable
fun TopicsStep(viewModel: OnboardingViewModel) {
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text("Pick 2–4 topics you'd like to practice", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "${viewModel.selectedTopics.size} of 4 selected",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MultiSelectCardGroup(
            options = topics,
            selectedIndices = topics.indices.filter { topics[it] in viewModel.selectedTopics }.toSet(),
            onSelect = { idx -> viewModel.toggleTopic(topics[idx]) }
        )
    }
}

@Composable
fun StyleStep(viewModel: OnboardingViewModel) {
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text("How do you want to sound?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = styles,
            selectedIndex = styles.indexOf(viewModel.speakingStyle),
            onSelect = { idx -> viewModel.speakingStyle = styles[idx] }
        )

        Spacer(Modifier.height(Spacing.sm))

        Text("How comfortable are you speaking?", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = comfortLevels,
            selectedIndex = comfortLevels.indexOf(viewModel.comfortLevel),
            onSelect = { idx -> viewModel.comfortLevel = comfortLevels[idx] }
        )

        Spacer(Modifier.height(Spacing.sm))

        Text("Typical recording length", style = MaterialTheme.typography.headlineMedium)
        SingleSelectCardGroup(
            options = lengthLabels,
            selectedIndex = lengths.indexOf(viewModel.preferredLength),
            onSelect = { idx -> viewModel.preferredLength = lengths[idx] }
        )
    }
}

@Composable
fun LanguagesStep(viewModel: OnboardingViewModel) {
    val langs = listOf("English", "Hindi", "Marathi", "Other")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text("Languages you speak", style = MaterialTheme.typography.headlineMedium)
        MultiSelectCardGroup(
            options = langs,
            selectedIndices = langs.indices.filter { langs[it] in viewModel.languages }.toSet(),
            onSelect = { idx -> viewModel.toggleLanguage(langs[idx]) }
        )
    }
}

@Composable
fun CompletionStep() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.screenPadding)
            .padding(top = Spacing.xxl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(60.dp))
        ) {
            Text(
                text = "✓",
                fontSize = 56.sp,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentSize(Alignment.Center)
            )
        }

        Spacer(Modifier.height(Spacing.xl))

        Text(
            text = "You're all set!",
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(Spacing.md))

        Text(
            text = "Your personalized prompts are ready. Let's do your first recording.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SingleSelectCardGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        options.forEachIndexed { index, option ->
            StandardCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelect(index) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .border(
                                width = 2.dp,
                                color = if (index == selectedIndex) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                    ) {
                        if (index == selectedIndex) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                                    .align(Alignment.Center)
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
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        options.forEachIndexed { index, option ->
            val isSelected = index in selectedIndices
            StandardCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelect(index) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .border(
                                width = 2.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(6.dp)
                            )
                    ) {
                        if (isSelected) {
                            Text(
                                text = "✓",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }
        }
    }
}
