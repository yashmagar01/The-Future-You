package com.thefutureyou.app.ui.screens.onboarding

import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thefutureyou.app.character.CharacterComposable
import com.thefutureyou.app.character.CharacterSize
import com.thefutureyou.app.character.CharacterState
import com.thefutureyou.app.character.CharacterViewModel
import com.thefutureyou.app.character.rememberCharacterViewModel
import com.thefutureyou.app.ui.components.AnimatedCard
import com.thefutureyou.app.ui.theme.brandPrimary
import com.thefutureyou.app.ui.theme.brandSecondary

@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    onComplete: () -> Unit
) {
    val viewModel = rememberCharacterViewModel()
    var currentStep by remember { mutableStateOf(0) }
    var userName by remember { mutableStateOf("") }
    var selectedGoals by remember { mutableStateOf<Set<String>>(emptySet()) }
    var notificationPermission by remember { mutableStateOf(false) }
    
    val steps = listOf(
        OnboardingStep(0, "Welcome", "Welcome to The Future Your personal growth companion"),
        OnboardingStep(1, "Your Name", "What should we call you?"),
        OnboardingStep(2, "Your Goals", "What do you want to improve?"),
        OnboardingStep(3, "Notifications", "Stay on track with reminders"),
        OnboardingStep(4, "Ready!", "You're all set to begin")
    )
    
    val goals = listOf(
        "Speak more clearly",
        "Reduce filler words",
        "Improve vocabulary",
        "Build confidence",
        "Practice storytelling",
        "Prepare for interviews"
    )
    
    // Character responds to steps
    androidx.compose.runtime.LaunchedEffect(currentStep) {
        when (currentStep) {
            0 -> viewModel.transitionTo(CharacterState.HAPPY)
            1 -> viewModel.transitionTo(CharacterState.ENCOURAGING)
            2 -> viewModel.transitionTo(CharacterState.THINKING)
            3 -> viewModel.transitionTo(CharacterState.LISTENING)
            4 -> viewModel.celebrate()
        }
    }
    
    Surface(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Progress indicator
            OnboardingProgressIndicator(
                currentStep = currentStep,
                totalSteps = steps.size
            )
            
            // Content
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    // Character
                    CharacterComposable(
                        size = CharacterSize.XLARGE,
                        viewModel = viewModel
                    )
                    
                    // Step content
                    when (currentStep) {
                        0 -> WelcomeStep(onNext = { currentStep = 1 })
                        1 -> NameStep(
                            name = userName,
                            onNameChange = { userName = it },
                            onNext = { if (userName.isNotBlank()) currentStep = 2 }
                        )
                        2 -> GoalsStep(
                            goals = goals,
                            selectedGoals = selectedGoals,
                            onGoalToggle = { goal ->
                                val newSet = selectedGoals.toMutableSet()
                                if (goal in newSet) newSet.remove(goal) else newSet.add(goal)
                                selectedGoals = newSet
                            },
                            onNext = { if (selectedGoals.isNotEmpty()) currentStep = 3 }
                        )
                        3 -> NotificationsStep(
                            enabled = notificationPermission,
                            onToggle = { notificationPermission = it },
                            onNext = { currentStep = 4 }
                        )
                        4 -> ReadyStep(onComplete = onComplete)
                    }
                }
            }
            
            // Navigation buttons
            OnboardingNavigation(
                currentStep = currentStep,
                totalSteps = steps.size,
                canProceed = when (currentStep) {
                    0 -> true
                    1 -> userName.isNotBlank()
                    2 -> selectedGoals.isNotEmpty()
                    3 -> true
                    4 -> false
                    else -> false
                },
                onNext = { currentStep++ },
                onBack = { if (currentStep > 0) currentStep-- },
                onComplete = onComplete
            )
        }
    }
}

data class OnboardingStep(
    val index: Int,
    val title: String,
    val subtitle: String
)

@Composable
fun OnboardingProgressIndicator(
    currentStep: Int,
    totalSteps: Int
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            (0 until totalSteps).forEach { index ->
                val isActive = index <= currentStep
                val isCurrent = index == currentStep
                
                val scale by animateFloatAsState(
                    targetValue = if (isCurrent) 1.2f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f)
                )
                
                val color by androidx.compose.animation.animateColorAsState(
                    targetValue = if (isActive) brandPrimary else MaterialTheme.colorScheme.outlineVariant,
                    animationSpec = tween(300)
                )
                
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isCurrent) 16.dp else 12.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .background(color, androidx.compose.foundation.shape.CircleShape)
                    )
                    
                    if (index < totalSteps - 1) {
                        androidx.compose.ui.graphics.Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .height(2.dp)
                                .padding(horizontal = 4.dp)
                        ) {
                            drawLine(
                                color = if (index < currentStep) brandPrimary else MaterialTheme.colorScheme.outlineVariant,
                                start = androidx.compose.ui.unit.Offset(0f, 1.dp.toPx()),
                                end = androidx.compose.ui.unit.Offset(size.width, 1.dp.toPx()),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WelcomeStep(onNext: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Welcome to The Future You",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Text(
            text = "Your personal AI companion for communication growth. Practice speaking, get feedback, and track your progress.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
    }
}

@Composable
fun NameStep(
    name: String,
    onNameChange: (String) -> Unit,
    onNext: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "What's your name?",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Text(
            text = "We'll use this to personalize your experience.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        androidx.compose.material3.TextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier
                .fillMaxWidth()
                .width(300.dp),
            placeholder = { Text(text = "Enter your name") },
            singleLine = true,
            colors = TextFieldDefaults.textFieldColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
        )
    }
}

@Composable
fun GoalsStep(
    goals: List<String>,
    selectedGoals: Set<String>,
    onGoalToggle: (String) -> Unit,
    onNext: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "What are your goals?",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Text(
            text = "Select all that apply (choose at least one)",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            goals.forEach { goal ->
                GoalChip(
                    text = goal,
                    isSelected = goal in selectedGoals,
                    onClick = { onGoalToggle(goal) }
                )
            }
        }
    }
}

@Composable
fun GoalChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isSelected) brandPrimary else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(200)
    )
    
    val contentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200)
    )
    
    AnimatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .width(300.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor
            )
            
            Icon(
                imageVector = if (isSelected) 
                    androidx.compose.material.icons.filled.CheckCircle 
                else 
                    androidx.compose.material.icons.filled.Circle,
                contentDescription = "",
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun NotificationsStep(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "Stay on track",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Text(
            text = "Get gentle reminders to practice daily. We'll never spam you.",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        AnimatedCard(
            onClick = { onToggle(!enabled) },
            modifier = Modifier
                .fillMaxWidth()
                .width(300.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Daily Practice Reminders",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Receive a notification at your preferred time",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                androidx.compose.material3.Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = brandPrimary,
                        checkedTrackColor = brandPrimary.copy(alpha = 0.5f)
                    )
                )
            }
        }
    }
}

@Composable
fun ReadyStep(onComplete: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "You're all set! 🎉",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        Text(
            text = "Your journey to better communication starts now. Let's grow together!",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
        
        AnimatedCard(
            onClick = onComplete,
            modifier = Modifier
                .fillMaxWidth()
                .width(300.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.filled.RocketLaunch,
                    contentDescription = "",
                    tint = brandPrimary,
                    modifier = Modifier.size(24.dp).padding(end = 8.dp)
                )
                Text(
                    text = "Begin Your Journey",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = brandPrimary
                )
            }
        }
    }
}

@Composable
fun OnboardingNavigation(
    currentStep: Int,
    totalSteps: Int,
    canProceed: Boolean,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onComplete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Back button
            if (currentStep > 0) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.width(100.dp).height(50.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(25.dp)
                ) {
                    Text(text = "Back", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(100.dp))
            }
            
            // Next/Complete button
            if (currentStep < totalSteps - 1) {
                androidx.compose.material3.FilledButton(
                    onClick = if (canProceed) onNext else null,
                    modifier = Modifier.width(140.dp).height(50.dp),
                    colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                        containerColor = if (canProceed) brandPrimary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(25.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Next", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Icon(
                            imageVector = androidx.compose.material.icons.filled.ChevronRight,
                            contentDescription = "",
                            modifier = Modifier.size(20.dp).padding(start = 8.dp)
                        )
                    }
                }
            } else {
                androidx.compose.material3.FilledButton(
                    onClick = onComplete,
                    modifier = Modifier.width(180.dp).height(50.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(25.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.filled.Check,
                            contentDescription = "",
                            modifier = Modifier.size(20.dp).padding(end = 8.dp)
                        )
                        Text(text = "Get Started", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}