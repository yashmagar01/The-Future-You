@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yash.futureyou.presentation.play

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.presentation.components.CircularProgressRing
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

/* ------------------------------------------------------------------ */
/* 9. Eye Contact & Body Language (posture_hold)                      */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionPostureHoldStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val cues = remember(level.id) {
        level.game.challenges.filter { it.isNotBlank() }.ifEmpty {
            listOf("Shoulders back", "Look at lens", "Relaxed smile")
        }
    }
    val totalSeconds = 20.0
    var elapsed by remember(level.id) { mutableStateOf(0.0) }
    var running by remember(level.id) { mutableStateOf(false) }
    var completed by remember(level.id) { mutableStateOf(false) }
    var cheeredHalfway by remember(level.id) { mutableStateOf(false) }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var showCamera by remember(level.id) { mutableStateOf(false) }
    var cameraError by remember(level.id) { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        if (granted) {
            cameraError = null
            showCamera = true
        } else {
            showCamera = false
            cameraError = "Camera permission is off. No problem — keep holding with the timer."
            onHint("No camera? No problem — keep holding")
        }
    }

    val checkpoints = remember(cues) {
        cues.indices.map { index -> ((index + 1).toDouble() / (cues.size + 1).toDouble()) * totalSeconds }
    }
    val checkedCount = if (completed) cues.size else cues.indices.count { elapsed >= checkpoints[it] }

    ReportStep(checkedCount.coerceAtLeast(1), cues.size.coerceAtLeast(1), onStep)

    LaunchedEffect(level.id) {
        onHint("Sit tall, shoulders back, soft smile")
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (running && elapsed < totalSeconds) {
            delay(100L)
            elapsed = (elapsed + 0.1).coerceAtMost(totalSeconds)
            if (!cheeredHalfway && elapsed >= 10.0) {
                cheeredHalfway = true
                onHint("Halfway there — stay tall and steady")
            }
        }
        if (running && elapsed >= totalSeconds) {
            completed = true
            running = false
        }
    }

    LaunchedEffect(completed) {
        if (completed) {
            onHint("20 seconds! Strong, steady presence")
            delay(700L)
            val result = LevelScoring.postureHold(elapsed, totalSeconds)
            onFinish(result.score, result.metrics)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillLabel(
            text = "20-SECOND HOLD",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = when {
                completed -> "Complete!"
                running -> "Holding"
                else -> "Ready"
            },
            containerColor = if (completed) palette.successContainer else if (running) palette.warningContainer else palette.brandPrimarySoft,
            contentColor = if (completed) palette.onSuccessContainer else if (running) palette.onWarningContainer else palette.brandPrimary
        )
    }

    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressRing(
            progress = (elapsed / totalSeconds).toFloat().coerceIn(0f, 1f),
            size = 208.dp,
            strokeWidth = 14.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            progressColor = if (completed) palette.success else palette.brandPrimary
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CompanionCharacter(
                    mood = when {
                        completed -> CompanionMood.CELEBRATING
                        elapsed >= 10.0 -> CompanionMood.CELEBRATING
                        running -> CompanionMood.WELCOMING
                        else -> CompanionMood.ENCOURAGING
                    },
                    size = 68.dp
                )
                Text(
                    text = "${(totalSeconds - elapsed).coerceAtLeast(0.0).roundToInt()}s",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "of 20 seconds",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
            }
        }
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cues.forEachIndexed { index, cue ->
            val done = completed || elapsed >= checkpoints.getOrElse(index) { totalSeconds }
            Surface(
                shape = AppShapes.Pill,
                color = if (done) palette.successContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, if (done) palette.success else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (done) palette.success else palette.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = cue,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (done) palette.onSuccessContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showCamera && cameraGranted) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(AppShapes.Card)
        ) {
            PlayCameraPreview(
                modifier = Modifier.fillMaxSize(),
                onCameraError = { error ->
                    cameraError = error.ifBlank { "Camera isn't available. Keep holding with the timer." }
                    showCamera = false
                }
            )
        }
    }

    cameraError?.let { message ->
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.infoContainer,
            border = BorderStroke(1.dp, palette.info.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = palette.onInfoContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onInfoContainer
                )
            }
        }
    }

    FutureYouPrimaryButton(
        text = when {
            completed -> "FINISHING…"
            running -> "HOLDING STEADY…"
            else -> "START HOLD"
        },
        onClick = {
            if (!running && !completed) {
                running = true
                onHint("Keep your eyes steady and breathe")
            }
        },
        enabled = !running && !completed,
        modifier = Modifier.fillMaxWidth()
    )

    FutureYouSecondaryButton(
        text = if (showCamera && cameraGranted) "CAMERA CHECK ON" else "CHECK WITH CAMERA (OPTIONAL)",
        leadingIcon = Icons.Rounded.Videocam,
        onClick = {
            if (showCamera) {
                showCamera = false
            } else if (cameraGranted) {
                cameraError = null
                showCamera = true
            } else {
                cameraLauncher.launch(Manifest.permission.CAMERA)
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = "Camera is optional — the guided timer works on its own.",
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = palette.mutedText,
        textAlign = TextAlign.Center
    )
}

/* ------------------------------------------------------------------ */
/* 10 & 15. Voice 3P / Steady Pace (say_three_ways)                   */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionSayThreeWaysStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val paceMode = remember(level.id) {
        level.game.emotions.getOrNull(1)?.contains("GOOD", ignoreCase = true) == true
    }
    if (paceMode) {
        MissionSteadyPaceStage(level, onStep, onHint, onFinish)
    } else {
        MissionVoiceStylesStage(level, onStep, onHint, onFinish)
    }
}

@Composable
private fun MissionVoiceStylesStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val palette = FutureYouThemeTokens.colors
    val styles = remember(level.id) {
        level.game.emotions.filter { it.isNotBlank() }.ifEmpty {
            listOf("1. TOO FAST", "2. CALM & CLEAR", "3. PAUSE FOR IMPACT")
        }
    }
    val sentence = remember(level.id) {
        level.game.prompt?.takeIf { it.isNotBlank() } ?: level.prompt
    }
    var styleIndex by remember(level.id) { mutableIntStateOf(0) }
    val safeStyle = styleIndex.coerceIn(0, styles.lastIndex)
    var speaking by remember(level.id) { mutableStateOf(false) }
    var spoken by remember(level.id) { mutableStateOf(false) }
    val isLastStyle = safeStyle == styles.lastIndex

    ReportStep(safeStyle + 1, styles.size, onStep)

    LaunchedEffect(safeStyle) {
        onHint(if (safeStyle == 0) "Try the line in this voice style" else "New style — have fun with your voice")
    }

    LaunchedEffect(speaking) {
        if (speaking) {
            delay(2000L)
            speaking = false
            spoken = true
            onHint(if (isLastStyle) "Lovely! Tap FINISH when ready" else "Lovely! Try the next style")
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillLabel(
            text = "STYLE ${safeStyle + 1} OF ${styles.size}",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = if (spoken) "Style done" else if (speaking) "Listening…" else "Ready",
            containerColor = if (spoken) palette.successContainer else palette.brandPrimarySoft,
            contentColor = if (spoken) palette.onSuccessContainer else palette.brandPrimary
        )
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("SAY IT LIKE THIS")
        Text(
            text = styles[safeStyle],
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = palette.brandPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = "“$sentence”",
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            SpeakingWaveform(active = speaking)
        }
    }

    when {
        speaking -> FutureYouPrimaryButton(
            text = "LISTENING… SPEAK NOW",
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )
        spoken -> FutureYouPrimaryButton(
            text = if (isLastStyle) "FINISH ->" else "NEXT STYLE ->",
            onClick = {
                if (isLastStyle) {
                    val result = LevelScoring.guidedSelfCheck(
                        styles.size, styles.size, level.unlockAfterScore, "Voice styles"
                    )
                    onFinish(result.score, result.metrics)
                } else {
                    styleIndex = safeStyle + 1
                    speaking = false
                    spoken = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        else -> FutureYouPrimaryButton(
            text = "TAP TO SPEAK",
            onClick = { speaking = true },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MissionSteadyPaceStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val palette = FutureYouThemeTokens.colors
    val paragraph = remember(level.id) {
        level.game.prompt?.takeIf { it.isNotBlank() } ?: level.prompt
    }
    val maxSeconds = 30.0
    var started by remember(level.id) { mutableStateOf(false) }
    var running by remember(level.id) { mutableStateOf(false) }
    var elapsed by remember(level.id) { mutableStateOf(0.0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }

    val scoreFor: (Double) -> Int = { seconds ->
        when {
            seconds >= 15.0 && seconds <= 20.0 -> 100
            (seconds >= 12.0 && seconds < 15.0) || (seconds > 20.0 && seconds <= 24.0) -> 90
            (seconds >= 8.0 && seconds < 12.0) || (seconds > 24.0 && seconds <= 30.0) -> 82
            else -> 78
        }
    }

    val finishPace: (Double) -> Unit = { seconds ->
        if (!finishedLocal) {
            finishedLocal = true
            running = false
            val result = LevelScoring.steadyPace(LevelScoring.wordCount(paragraph), seconds)
            onFinish(result.score, result.metrics)
        }
    }

    ReportStep(1, 1, onStep)

    LaunchedEffect(level.id) {
        onHint("Read clearly and aim for the green zone")
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (running && elapsed < maxSeconds) {
            delay(100L)
            elapsed = (elapsed + 0.1).coerceAtMost(maxSeconds)
        }
        if (running && elapsed >= maxSeconds) {
            finishPace(elapsed)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillLabel(
            text = "STEADY PACE",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = when {
                !started -> "Ready"
                running -> "Reading… ${elapsedTenths(elapsed)}s"
                else -> "Done"
            },
            containerColor = if (running) palette.warningContainer else palette.brandPrimarySoft,
            contentColor = if (running) palette.onWarningContainer else palette.brandPrimary
        )
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("READ THIS PARAGRAPH")
        Text(
            text = paragraph,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
    ) {
        val meterWidth = maxWidth
        val fraction = (elapsed.coerceIn(0.0, maxSeconds) / maxSeconds).toFloat()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(AppShapes.Pill)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Row(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                    Box(Modifier.weight(0.5f).height(20.dp).background(palette.warning.copy(alpha = 0.55f)))
                    Box(Modifier.weight(1f / 6f).height(20.dp).background(palette.success.copy(alpha = 0.90f)))
                    Box(Modifier.weight(1f / 3f).height(20.dp).background(palette.destructive.copy(alpha = 0.55f)))
                }
                Box(
                    modifier = Modifier
                        .offset(x = (meterWidth - 4.dp) * fraction)
                        .width(4.dp)
                        .height(20.dp)
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "TOO SLOW",
                    modifier = Modifier.weight(0.45f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.mutedText,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Text(
                    text = "GOOD ZONE",
                    modifier = Modifier.weight(0.22f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = palette.success,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Text(
                    text = "TOO FAST",
                    modifier = Modifier.weight(0.33f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.mutedText,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }

    if (started) {
        Text(
            text = "Target: 15–20 seconds — your time: ${elapsedTenths(elapsed)}s",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelMedium,
            color = if (elapsed >= 15.0 && elapsed <= 20.0) palette.success else palette.mutedText,
            textAlign = TextAlign.Center
        )
    }

    if (running) {
        FutureYouPrimaryButton(
            text = "I'M DONE",
            onClick = { finishPace(elapsed) },
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        FutureYouPrimaryButton(
            text = "START READING",
            onClick = {
                started = true
                elapsed = 0.0
                running = true
                onHint("Keep steady — aim for the green zone")
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun elapsedTenths(seconds: Double): String {
    val tenths = (seconds * 10.0).roundToInt().coerceAtLeast(0)
    return "${tenths / 10}.${tenths % 10}"
}

/* ------------------------------------------------------------------ */
/* 17. Calm Under Conflict & Pressure (curveball)                     */
/* ------------------------------------------------------------------ */

private enum class CurveballPhase { BREATH, QUESTION, ANSWERING }

@Composable
internal fun MissionCurveballStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val palette = FutureYouThemeTokens.colors
    val question = remember(level.id) {
        level.game.topics.firstOrNull { it.isNotBlank() } ?: level.prompt
    }
    val starterHint = remember(level.id) {
        level.game.prompt?.takeIf { it.isNotBlank() } ?: "Start with: I see your point..."
    }
    var phase by remember(level.id) { mutableStateOf(CurveballPhase.BREATH) }
    var breathLeft by remember(level.id) { mutableIntStateOf(3) }
    var answerLeft by remember(level.id) { mutableStateOf(20.0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }

    val step = when (phase) {
        CurveballPhase.BREATH -> 1
        CurveballPhase.QUESTION -> 2
        CurveballPhase.ANSWERING -> 3
    }
    ReportStep(step, 3, onStep)

    LaunchedEffect(level.id) {
        onHint("One calm breath first — then answer calmly")
        for (second in 3 downTo 1) {
            breathLeft = second
            delay(1000L)
        }
        breathLeft = 0
        phase = CurveballPhase.QUESTION
        onHint("Now answer calmly — use the starter hint")
    }

    LaunchedEffect(phase) {
        if (phase != CurveballPhase.ANSWERING) return@LaunchedEffect
        while (answerLeft > 0.0 && !finishedLocal) {
            delay(100L)
            answerLeft = (answerLeft - 0.1).coerceAtLeast(0.0)
        }
        if (!finishedLocal && answerLeft <= 0.0) {
            finishedLocal = true
            val result = LevelScoring.curveball(
                breathCompleted = true,
                answeredWithinTime = false,
                answerSeconds = 20.0
            )
            onFinish(result.score, result.metrics)
        }
    }

    if (phase == CurveballPhase.BREATH) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressRing(
                progress = ((3 - breathLeft).coerceIn(0, 3)) / 3f,
                size = 212.dp,
                strokeWidth = 14.dp,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                progressColor = palette.info
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompanionCharacter(mood = CompanionMood.PAUSED, size = 68.dp)
                    Text(
                        text = "BREATHE",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.brandPrimary
                    )
                    Text(
                        text = "$breathLeft",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Text(
            text = "One slow breath in… and out. Stay calm.",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )
        FutureYouPrimaryButton(
            text = "TAKE A CALM BREATH",
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillLabel(
                text = "CURVEBALL QUESTION",
                containerColor = palette.warningContainer,
                contentColor = palette.onWarningContainer
            )
            StatusChip(
                label = if (phase == CurveballPhase.ANSWERING) "Answering…" else "Your turn",
                containerColor = palette.brandPrimarySoft,
                contentColor = palette.brandPrimary
            )
        }

        StageCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("SURPRISE QUESTION")
            Text(
                text = question,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.infoContainer,
                border = BorderStroke(1.dp, palette.info.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = palette.onInfoContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionLabel("STARTER HINT", color = palette.onInfoContainer)
                        Text(
                            text = starterHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (phase == CurveballPhase.ANSWERING) {
            val secondsLeft = ceil(answerLeft).toInt().coerceIn(0, 20)
            val elapsedFraction = ((20.0 - answerLeft) / 20.0).toFloat().coerceIn(0f, 1f)
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressRing(
                    progress = elapsedFraction,
                    size = 132.dp,
                    strokeWidth = 11.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    progressColor = if (secondsLeft <= 5) palette.destructive else palette.brandPrimary
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${secondsLeft}s",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "left",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedText
                        )
                    }
                }
            }
            FutureYouPrimaryButton(
                text = "I'M DONE",
                onClick = {
                    if (!finishedLocal) {
                        finishedLocal = true
                        val result = LevelScoring.curveball(
                            breathCompleted = true,
                            answeredWithinTime = true,
                            answerSeconds = (20.0 - answerLeft).coerceAtLeast(0.0)
                        )
                        onFinish(result.score, result.metrics)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            FutureYouPrimaryButton(
                text = "TAP TO ANSWER",
                onClick = {
                    phase = CurveballPhase.ANSWERING
                    answerLeft = 20.0
                    onHint(starterHint)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* 13. Five Habits to Stop (filler_hunt)                              */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionFillerHuntStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {}
) {
    val palette = FutureYouThemeTokens.colors
    val sentences = remember(level.id) {
        val raw = level.game.fillers.orEmpty()
            .split("||")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        raw.ifEmpty { listOf("Um, I actually wanted to share, uh, one idea.") }
    }
    var roundIndex by remember(level.id) { mutableIntStateOf(0) }
    val safeRound = roundIndex.coerceIn(0, sentences.lastIndex)
    val sentence = sentences[safeRound]
    val tokens = remember(sentence) { splitWords(sentence) }
    val fillerIndices = remember(sentence) {
        tokens.indices.filter { normalizeWord(tokens[it]) in PlayScoring.FILLER_WORDS }.toSet()
    }
    // Total fillers across every sentence; advancement requires finding all of each sentence,
    // so at finish the user has found the full aggregate set.
    val totalFillerCount = remember(sentences) {
        sentences.sumOf { s ->
            splitWords(s).count { w -> normalizeWord(w) in PlayScoring.FILLER_WORDS }
        }
    }
    var found by remember(level.id, safeRound) { mutableStateOf(setOf<Int>()) }
    var wrongTaps by remember(level.id) { mutableIntStateOf(0) }
    var wrongIndex by remember(level.id, safeRound) { mutableStateOf<Int?>(null) }
    var wrongMessage by remember(level.id, safeRound) { mutableStateOf<String?>(null) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }

    val allFound = found.containsAll(fillerIndices)
    val isLastSentence = safeRound == sentences.lastIndex

    ReportStep(safeRound + 1, sentences.size, onStep)

    LaunchedEffect(level.id) {
        onHint("Tap every filler word in the sentence")
    }

    LaunchedEffect(wrongIndex) {
        val target = wrongIndex
        if (target != null) {
            delay(650L)
            if (wrongIndex == target) wrongIndex = null
        }
    }

    val tapToken: (Int) -> Unit = { tokenIndex ->
        if (!finishedLocal && tokenIndex !in found) {
            if (tokenIndex in fillerIndices) {
                val updated = found + tokenIndex
                found = updated
                wrongMessage = null
                wrongIndex = null
                onAnswer(true)
                if (updated.containsAll(fillerIndices)) {
                    onHint("All found! Tap NEXT SENTENCE ->")
                } else {
                    onHint("Found ${updated.size} of ${fillerIndices.size} — keep looking")
                }
            } else {
                wrongTaps += 1
                wrongIndex = tokenIndex
                onAnswer(false)
                val cleaned = tokens[tokenIndex].trim(',', '.', '!', '?', ';', ':', '“', '”', '"')
                wrongMessage = "“$cleaned” isn't a filler. Try another word."
                onHint("Not a filler — look for hesitation words")
            }
        }
    }

    val advance: () -> Unit = {
        if (allFound && !finishedLocal) {
            if (safeRound < sentences.lastIndex) {
                roundIndex = safeRound + 1
                wrongMessage = null
                wrongIndex = null
                onHint("Read the next sentence and tap fillers")
            } else {
                finishedLocal = true
                val result = LevelScoring.fillerHunt(totalFillerCount, totalFillerCount, wrongTaps)
                onFinish(result.score, result.metrics)
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillLabel(
            text = "SENTENCE ${safeRound + 1} OF ${sentences.size}",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = "Found ${found.size} of ${fillerIndices.size}",
            containerColor = if (allFound) palette.successContainer else palette.brandPrimarySoft,
            contentColor = if (allFound) palette.onSuccessContainer else palette.brandPrimary
        )
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("TAP EVERY FILLER WORD")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tokens.forEachIndexed { tokenIndex, token ->
                val isFound = tokenIndex in found
                val isWrong = wrongIndex == tokenIndex
                val container = when {
                    isFound -> palette.successContainer
                    isWrong -> palette.warningContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                val border = when {
                    isFound -> palette.success
                    isWrong -> palette.warning
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                val contentColor = when {
                    isFound -> palette.onSuccessContainer
                    isWrong -> palette.onWarningContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    onClick = { tapToken(tokenIndex) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = AppShapes.Pill,
                    color = container,
                    border = BorderStroke(if (isFound || isWrong) 1.5.dp else 1.dp, border)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = token,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = contentColor
                        )
                    }
                }
            }
        }
        if (allFound) {
            Text(
                text = "All fillers found — great ear!",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.success
            )
        }
    }

    wrongMessage?.let { message ->
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.warningContainer,
            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onWarningContainer
            )
        }
    }

    if (wrongTaps > 0) {
        Text(
            text = "Wrong taps: $wrongTaps",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedText,
            textAlign = TextAlign.Center
        )
    }

    FutureYouPrimaryButton(
        text = if (allFound) {
            if (isLastSentence) "FINISH ->" else "NEXT SENTENCE ->"
        } else {
            "FIND ALL FILLERS"
        },
        onClick = advance,
        enabled = allFound,
        modifier = Modifier.fillMaxWidth()
    )
}
