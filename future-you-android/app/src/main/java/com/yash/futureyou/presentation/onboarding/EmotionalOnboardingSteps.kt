package com.yash.futureyou.presentation.onboarding

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouBrandMark
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import java.util.Locale
import java.util.UUID

// =============================================================================
// PERSONALIZED EMOTIONAL STORY ARC (~60–90 seconds total)
// Strictly respects the device/app theme (Light or Dark) — never forces dark.
// =============================================================================

internal object EmotionalScripts {
    fun realityCheck(roleLabel: String, goalLabel: String): String =
        "Can I ask you something honest? As a $roleLabel trying to $goalLabel, " +
            "have you ever wondered how far ahead you'd be if your voice matched your real potential? " +
            "You have dreams and ideas. Knowing the answer isn't enough when hesitation takes the mic."

    const val MISSED_OPPORTUNITIES =
        "Think about it for a moment. How many times did you want to speak up, but stayed silent? " +
            "How many opportunities slipped past because doubt whispered you weren't ready? " +
            "Sometimes the biggest wall isn't the world — it's the hesitation we carry inside."

    const val COMFORTING_HOPE =
        "Hey — it's not your fault. Nobody taught us how to practice speaking. " +
            "Schools test what you write, rarely how you sound when your heart is racing. " +
            "You don't need to be perfect or compete with anyone. You just need a safe mirror to hear yourself, and a chance to begin."

    fun excitedPathway(goalLabel: String): String =
        "Now imagine a different moment. You step in to $goalLabel — calm voice, clear thoughts, steady pace. " +
            "No rambling, no second-guessing every word. " +
            "And here's the best part: you don't need hours a day. Just a few honest minutes can change how people hear you — and how you see yourself."

    const val MEET_FUTURE_YOU =
        "Welcome to The Future You. This isn't about becoming someone else — it's about unlocking the confident voice already inside you. " +
            "Short lessons show you what works. Speaking missions make it a habit. Private feedback acts as your honest mirror. Let's build your plan."
}

internal fun friendlyRolePhrase(rawRole: String): String = when {
    rawRole.contains("Student", ignoreCase = true) -> "student"
    rawRole.contains("Job seeker", ignoreCase = true) -> "job seeker"
    rawRole.contains("exam", ignoreCase = true) -> "exam aspirant"
    rawRole.contains("Public speaker", ignoreCase = true) -> "speaker"
    rawRole.contains("Content creator", ignoreCase = true) -> "creator"
    rawRole.contains("Professional", ignoreCase = true) -> "professional"
    rawRole.contains("Personal", ignoreCase = true) -> "learner"
    else -> "person with big goals"
}

internal fun friendlyGoalPhrase(rawGoal: String): String = when {
    rawGoal.contains("confidence", ignoreCase = true) -> "build unshakable confidence"
    rawGoal.contains("clarity", ignoreCase = true) -> "speak with clarity"
    rawGoal.contains("interview", ignoreCase = true) -> "ace your interviews"
    rawGoal.contains("presentation", ignoreCase = true) -> "own every presentation"
    rawGoal.contains("storytelling", ignoreCase = true) -> "tell unforgettable stories"
    rawGoal.contains("journaling", ignoreCase = true) -> "express yourself every day"
    rawGoal.contains("nervous", ignoreCase = true) -> "stay calm when speaking"
    else -> "grow as a communicator"
}

internal class OnboardingVoiceSpeaker(
    private val tts: TextToSpeech?,
    private val onSpeakingChanged: (Boolean) -> Unit
) {
    private var ready by mutableStateOf(false)

    fun markReady(success: Boolean) {
        ready = success
    }

    fun speak(text: String, speechRate: Float = 0.95f, pitch: Float = 1.0f) {
        val engine = tts ?: return
        if (!ready) return
        engine.setSpeechRate(speechRate)
        engine.setPitch(pitch)
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        onSpeakingChanged(true)
    }

    fun stop() {
        runCatching { tts?.stop() }
        onSpeakingChanged(false)
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        onSpeakingChanged(false)
    }
}

@Composable
internal fun rememberOnboardingVoiceSpeaker(): Pair<OnboardingVoiceSpeaker, Boolean> {
    val context = LocalContext.current
    var isSpeaking by remember { mutableStateOf(false) }

    val speaker = remember(context) {
        var holder: OnboardingVoiceSpeaker? = null
        val engine = runCatching {
            TextToSpeech(context.applicationContext) { status ->
                holder?.markReady(status == TextToSpeech.SUCCESS)
            }.apply {
                language = Locale.getDefault()
                setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking = true
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeaking = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                    }
                })
            }
        }.getOrNull()
        OnboardingVoiceSpeaker(engine) { isSpeaking = it }.also { holder = it }
    }

    DisposableEffect(speaker) {
        onDispose { speaker.release() }
    }
    return speaker to isSpeaking
}

@Composable
internal fun VoiceScriptPill(
    label: String,
    isSpeaking: Boolean,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()

    val infinite = rememberInfiniteTransition(label = "eq_bars")
    val barPhase by if (isSpeaking && animationsEnabled) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eq_phase"
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    Surface(
        shape = AppShapes.Pill,
        color = palette.selectedCardFill,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier
            .clip(AppShapes.Pill)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(14.dp)
            ) {
                val weights = listOf(0.45f, 1.0f, 0.70f, 0.85f)
                weights.forEachIndexed { idx, w ->
                    val dynamic = if (isSpeaking) {
                        val wave = ((barPhase + idx * 0.25f) % 1f)
                        (4f + 10f * wave * w).dp
                    } else {
                        (4f + 5f * w).dp
                    }
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(dynamic)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Text(
                text = if (isSpeaking) "Speaking… Tap to stop" else "$label · Tap to hear",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// =============================================================================
// ARRIVAL — Dual-Profile Homescreen Logo + Emotional Hook
// =============================================================================
@Composable
internal fun SplashOnboardingStep() {
    val palette = FutureYouThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.lg, bottom = AppSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Spacer(Modifier.height(AppSpacing.sm))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 6.dp,
            modifier = Modifier.size(90.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(13.dp)) {
                FutureYouBrandMark(size = 64.dp)
            }
        }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold)) {
                    append("The Future ")
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)) {
                    append("You")
                }
            },
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
            textAlign = TextAlign.Center
        )
        Text(
            text = buildAnnotatedString {
                append("Your ideas deserve a voice\nthat people ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) {
                    append("actually remember.")
                }
            },
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(AppSpacing.xs))
        CompanionCharacter(
            mood = CompanionMood.WELCOMING,
            size = 136.dp,
            contentDescription = "Saarthi welcoming you"
        )
        Surface(
            shape = AppShapes.Pill,
            color = palette.brandPrimarySoft,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Text(
                text = "About 60 seconds · Private & personal",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

// =============================================================================
// STORY 1 — REALITY CHECK (follows device light/dark theme)
// =============================================================================
@Composable
internal fun RealityCheckStep(
    role: String,
    goal: String,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val rolePhrase = friendlyRolePhrase(role)
    val goalPhrase = friendlyGoalPhrase(goal)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        VoiceScriptPill(
            label = "Calm, honest voice",
            isSpeaking = isSpeaking,
            onClick = onToggleSpeak
        )
        CompanionCharacter(
            mood = CompanionMood.THOUGHTFUL,
            size = 130.dp,
            contentDescription = "Saarthi thoughtful"
        )
        Text(
            text = buildAnnotatedString {
                append("Knowing the answer isn't enough when your ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append("voice hesitates.")
                }
            },
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                lineHeight = 33.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Surface(
            shape = AppShapes.CardHero,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.mdPlus),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Text(
                    text = buildAnnotatedString {
                        append("As a ")
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) {
                            append(rolePhrase)
                        }
                        append(" trying to ")
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)) {
                            append(goalPhrase)
                        }
                        append(", your voice shapes how every room judges your talent — in the first 30 seconds.")
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Are you taking small steps toward it — or still waiting for the \"perfect moment\"?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText
                )
            }
        }
    }
}

// =============================================================================
// STORY 2 — COST OF SILENCE (follows device light/dark theme)
// =============================================================================
private data class ReflectionMoment(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
internal fun MissedOpportunitiesStep(
    selectedMoments: Set<String>,
    onToggleMoment: (String) -> Unit,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val moments = remember {
        listOf(
            ReflectionMoment("Stayed silent", "Had an idea, let someone else say it", Icons.AutoMirrored.Rounded.VolumeOff),
            ReflectionMoment("Feared judgment", "Worried about sounding nervous or wrong", Icons.Rounded.Bolt),
            ReflectionMoment("Doubted yourself", "Felt not ready enough to step up", Icons.Rounded.Psychology),
            ReflectionMoment("Postponed starting", "Said \"next week\" more than once", Icons.Rounded.HourglassEmpty)
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            CompanionCharacter(mood = CompanionMood.EMPATHETIC, size = 68.dp)
            Surface(
                shape = AppShapes.SpeechBubble,
                color = palette.selectedCardFill,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "\"The biggest wall usually isn't the world — it's the quiet doubt we carry inside.\"",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Text(
            text = buildAnnotatedString {
                append("How many moments have ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append("slipped past?")
                }
            },
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )

        VoiceScriptPill(
            label = "Empathetic voice",
            isSpeaking = isSpeaking,
            onClick = onToggleSpeak
        )

        Text(
            text = "Tap any that feel familiar — this stays private to you.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText
        )

        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            moments.forEach { moment ->
                val selected = moment.title in selectedMoments
                Surface(
                    shape = AppShapes.OptionRow,
                    color = if (selected) palette.selectedCardFill else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.OptionRow)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMoment(moment.title)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    if (selected) palette.brandPrimarySoft else MaterialTheme.colorScheme.surfaceContainer,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = moment.icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else palette.mutedText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = moment.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = moment.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    CircleShape
                                )
                                .border(
                                    width = if (selected) 0.dp else 1.5.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// STORY 3 — "IT'S NOT YOUR FAULT" TURNING POINT
// =============================================================================
@Composable
internal fun ComfortingHopeStep(
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = AppSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        VoiceScriptPill(
            label = "Warm, comforting voice",
            isSpeaking = isSpeaking,
            onClick = onToggleSpeak
        )
        CompanionCharacter(
            mood = CompanionMood.WELCOMING,
            size = 132.dp,
            contentDescription = "Saarthi smiling gently"
        )
        Text(
            text = buildAnnotatedString {
                append("It's ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append("not your fault.")
                }
                append("\nNobody taught you how to practice.")
            },
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                lineHeight = 33.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Surface(
            shape = AppShapes.CardHero,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.mdPlus),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Text(
                    text = "Confidence isn't a gift you're born with — it's a skill you build in private.",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Schools graded what you wrote, not how you spoke when your heart raced. " +
                        "You just need a safe mirror and a beginning.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = palette.mutedText
                )
            }
        }
    }
}

// =============================================================================
// STORY 4 — IMAGINE WHAT YOU ACHIEVE
// =============================================================================
@Composable
internal fun ExcitedPathwayStep(
    goal: String,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val goalPhrase = friendlyGoalPhrase(goal)
    val animationsEnabled = rememberAnimationsEnabled()
    val pathProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled) {
            pathProgress.snapTo(0f)
            pathProgress.animateTo(1f, tween(durationMillis = 1500))
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        VoiceScriptPill(
            label = "Excited & motivational",
            isSpeaking = isSpeaking,
            onClick = onToggleSpeak
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .align(Alignment.BottomCenter)
            ) {
                val w = size.width
                val h = size.height
                val curve = Path().apply {
                    moveTo(w * 0.04f, h * 0.85f)
                    cubicTo(w * 0.28f, h * 0.85f, w * 0.34f, h * 0.24f, w * 0.50f, h * 0.24f)
                    cubicTo(w * 0.66f, h * 0.24f, w * 0.72f, h * 0.85f, w * 0.96f, h * 0.85f)
                }
                drawPath(
                    path = curve,
                    color = primaryColor.copy(alpha = 0.20f),
                    style = Stroke(width = 16f, cap = StrokeCap.Round)
                )
                val measure = PathMeasure().apply { setPath(curve, false) }
                val drawn = Path()
                measure.getSegment(0f, measure.length * pathProgress.value, drawn, true)
                drawPath(
                    path = drawn,
                    brush = Brush.horizontalGradient(listOf(primaryColor, palette.warning)),
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
                drawCircle(color = primaryColor, radius = 7f, center = Offset(w * 0.04f, h * 0.85f))
                if (pathProgress.value > 0.92f) {
                    drawCircle(color = palette.warning, radius = 8f, center = Offset(w * 0.96f, h * 0.85f))
                }
            }
            CompanionCharacter(
                mood = CompanionMood.CELEBRATING,
                size = 112.dp,
                contentDescription = "Saarthi celebrating"
            )
        }

        Text(
            text = buildAnnotatedString {
                append("Imagine stepping up to ")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append(goalPhrase)
                }
                append(" — calmly.")
            },
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Clear thoughts. Steady pace. A few honest minutes a day changes everything.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )

        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                GrowthMiniCard(
                    icon = Icons.Rounded.Mic,
                    title = "Speak Confidently",
                    subtitle = "Clear voice & pace",
                    tint = MaterialTheme.colorScheme.primary,
                    bg = palette.brandPrimarySoft,
                    modifier = Modifier.weight(1f)
                )
                GrowthMiniCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Cut Fillers",
                    subtitle = "Replace \"um\" with pauses",
                    tint = palette.warning,
                    bg = palette.warningContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                GrowthMiniCard(
                    icon = Icons.Rounded.Explore,
                    title = "Own Any Room",
                    subtitle = "Talks & interviews",
                    tint = MaterialTheme.colorScheme.primary,
                    bg = palette.brandPrimarySoft,
                    modifier = Modifier.weight(1f)
                )
                GrowthMiniCard(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    title = "Real Growth",
                    subtitle = "Track daily streaks",
                    tint = MaterialTheme.colorScheme.primary,
                    bg = palette.brandPrimarySoft,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GrowthMiniCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(bg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = FutureYouThemeTokens.colors.mutedText
            )
        }
    }
}

// =============================================================================
// STORY 5 — HOW THE FUTURE YOU HELPS (Dash | Play | Learn | Score)
// =============================================================================
@Composable
internal fun MeetFutureYouStep(
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val modes = remember {
        listOf(
            "Dash" to "Daily goal ring, streak, and recent growth.",
            "Play" to "18 speaking missions that build real habit.",
            "Learn" to "18 short lessons matched to every skill.",
            "Score" to "Honest feedback on clarity, pace, fillers & tone."
        )
    }
    var activeMode by remember { mutableStateOf("Play") }
    val activeDesc = modes.firstOrNull { it.first == activeMode }?.second.orEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                modes.forEach { (key, _) ->
                    val selected = activeMode == key
                    Surface(
                        shape = AppShapes.OptionRow,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(AppShapes.OptionRow)
                            .clickable { activeMode = key }
                    ) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.selectedCardFill,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$activeMode: $activeDesc",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FutureYouBrandMark(size = 32.dp)
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
                        append("The Future ")
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) {
                        append("You")
                    }
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        CompanionCharacter(
            mood = CompanionMood.WELCOMING,
            size = 120.dp,
            contentDescription = "Saarthi smiling warmly"
        )

        Text(
            text = "Meet Future You",
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        VoiceScriptPill(
            label = "Warm welcome voice",
            isSpeaking = isSpeaking,
            onClick = onToggleSpeak
        )

        Surface(
            shape = AppShapes.CardHero,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "This isn't about becoming someone else. It's about unlocking the confident communicator already inside you.",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = palette.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(AppSpacing.md)
            )
        }
    }
}
