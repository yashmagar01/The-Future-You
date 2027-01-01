package com.yash.futureyou.presentation.play

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yash.futureyou.audio.KivoAudioManager
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens

/* ------------------------------------------------------------------ */
/* 6 & 7. Swipe Quiz (swipe_quiz) + 12. Listening Quiz (listening_quiz) */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionSwipeQuizStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {}
) {
    val palette = FutureYouThemeTokens.colors
    val items = remember(level.id) { level.game.quiz }
    if (items.isEmpty()) {
        MissionSimpleCompleteStage(onFinish)
        return
    }
    val labels = remember(level.id) { promptParts(level.game.prompt) }
    val trueLabel = labels.getOrNull(0)?.uppercase() ?: "TRUE"
    val falseLabel = labels.getOrNull(1)?.uppercase() ?: "FALSE"

    var index by remember(level.id) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, items.lastIndex)
    val item = items[safeIndex]
    var picked by remember(level.id, safeIndex) { mutableStateOf<Boolean?>(null) }
    var dragOffsetX by remember(level.id, safeIndex) { mutableFloatStateOf(0f) }
    var wrongCount by remember(level.id) { mutableIntStateOf(0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }

    val isLast = safeIndex == items.lastIndex
    val pickedValue = picked
    val isCorrect = pickedValue != null && pickedValue == item.answer
    val correctLabel = if (item.answer) trueLabel else falseLabel

    ReportStep(safeIndex + 1, items.size, onStep)

    LaunchedEffect(safeIndex) {
        onHint("Swipe right for $trueLabel, left for $falseLabel")
    }

    val answer: (Boolean) -> Unit = { value ->
        if (picked == null) {
            picked = value
            dragOffsetX = 0f
            val correct = value == item.answer
            if (!correct) wrongCount += 1
            onAnswer(correct)
            onHint(if (correct) "Correct! Tap NEXT -> to keep going" else "Good try — read why and continue")
        }
    }

    val advance: () -> Unit = {
        if (picked != null && !finishedLocal) {
            if (safeIndex < items.lastIndex) {
                index = safeIndex + 1
            } else {
                finishedLocal = true
                // Each card accepts a single answer, so wrong cards == wrongCount.
                val correctFirstTry = (items.size - wrongCount).coerceIn(0, items.size)
                val result = LevelScoring.quiz(correctFirstTry, items.size, wrongCount, "Correct")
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
            text = "CARD ${safeIndex + 1} OF ${items.size}",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = "Swipe or tap below",
            containerColor = palette.brandPrimarySoft,
            contentColor = palette.brandPrimary
        )
    }

    val displayOffset = if (picked == null) dragOffsetX else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = displayOffset
                rotationZ = displayOffset / 34f
            }
            .pointerInput(safeIndex, picked) {
                if (picked == null) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val threshold = 90f
                            when {
                                dragOffsetX > threshold -> answer(true)
                                dragOffsetX < -threshold -> answer(false)
                            }
                            dragOffsetX = 0f
                        },
                        onDragCancel = { dragOffsetX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-320f, 320f)
                        }
                    )
                }
            }
    ) {
        StageCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (picked == null) {
                    "Swipe right = $trueLabel · left = $falseLabel"
                } else if (isCorrect) {
                    "Nice call!"
                } else {
                    "Not quite — answer: $correctLabel"
                },
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )
            Text(
                text = "“${item.text}”",
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (picked != null) {
                val resultContainer = if (isCorrect) palette.successContainer else palette.warningContainer
                val resultContent = if (isCorrect) palette.onSuccessContainer else palette.onWarningContainer
                Surface(
                    shape = AppShapes.OptionRow,
                    color = resultContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = resultContent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isCorrect) "Correct — $correctLabel" else "Answer: $correctLabel",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = resultContent
                            )
                        }
                        Text(
                            text = item.explain,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    // Two labeled answer buttons are ALWAYS visible below the card, in addition to swipe.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val trueTone = when {
            picked == null -> OptionTone.NEUTRAL
            item.answer -> OptionTone.CORRECT
            picked == true -> OptionTone.WRONG
            else -> OptionTone.MUTED
        }
        val falseTone = when {
            picked == null -> OptionTone.NEUTRAL
            !item.answer -> OptionTone.CORRECT
            picked == false -> OptionTone.WRONG
            else -> OptionTone.MUTED
        }
        SwipeAnswerButton(
            label = trueLabel,
            tone = trueTone,
            enabled = picked == null,
            modifier = Modifier.weight(1f),
            onClick = { answer(true) }
        )
        SwipeAnswerButton(
            label = falseLabel,
            tone = falseTone,
            enabled = picked == null,
            modifier = Modifier.weight(1f),
            onClick = { answer(false) }
        )
    }

    FutureYouPrimaryButton(
        text = when {
            picked == null -> "CHOOSE $trueLabel OR $falseLabel"
            isLast -> "FINISH ->"
            else -> "NEXT CARD ->"
        },
        onClick = advance,
        enabled = picked != null,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SwipeAnswerButton(
    label: String,
    tone: OptionTone,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val container = when (tone) {
        OptionTone.NEUTRAL, OptionTone.SELECTED -> MaterialTheme.colorScheme.surface
        OptionTone.CORRECT -> palette.successContainer
        OptionTone.WRONG -> palette.warningContainer
        OptionTone.MUTED -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = when (tone) {
        OptionTone.NEUTRAL, OptionTone.SELECTED -> palette.brandPrimary.copy(alpha = 0.45f)
        OptionTone.CORRECT -> palette.success
        OptionTone.WRONG -> palette.warning
        OptionTone.MUTED -> palette.subtleDivider
    }
    val content = when (tone) {
        OptionTone.CORRECT -> palette.onSuccessContainer
        OptionTone.WRONG -> palette.onWarningContainer
        OptionTone.MUTED -> palette.mutedText
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = AppShapes.Card,
        color = container,
        border = BorderStroke(1.5.dp, border)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = content,
                textAlign = TextAlign.Center
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* 8. Starting a Conversation (pitch_builder)                         */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionPitchBuilderStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {}
) {
    val palette = FutureYouThemeTokens.colors
    val scenarios = remember(level.id) { level.game.challenges.map { parsePair(it, "||") } }
    val optionGroups = remember(level.id) { level.game.choices.chunked(3) }
    if (scenarios.isEmpty() || optionGroups.isEmpty()) {
        MissionSimpleCompleteStage(onFinish)
        return
    }

    var index by remember(level.id) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, scenarios.lastIndex)
    val scenario = scenarios[safeIndex]
    val options = optionGroups.getOrElse(safeIndex) { emptyList() }
    var solved by remember(level.id, safeIndex) { mutableStateOf(false) }
    var wrongIndices by remember(level.id, safeIndex) { mutableStateOf(setOf<Int>()) }
    var wrongTries by remember(level.id) { mutableIntStateOf(0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }
    val isLast = safeIndex == scenarios.lastIndex

    ReportStep(safeIndex + 1, scenarios.size, onStep)

    LaunchedEffect(safeIndex) {
        onHint("Pick the friendliest, most natural opener")
    }

    val choose: (Int) -> Unit = { optionIndex ->
        if (!solved) {
            val choice = options.getOrNull(optionIndex)
            if (choice != null && optionIndex !in wrongIndices) {
                if (choice.correct) {
                    solved = true
                    onAnswer(true)
                    onHint(scenario.second.ifBlank { "Warm and natural — that's the one" })
                } else {
                    wrongIndices = wrongIndices + optionIndex
                    wrongTries += 1
                    onAnswer(false)
                    onHint("Not quite — try a warmer, easier opener")
                }
            }
        }
    }

    val advance: () -> Unit = {
        if (solved && !finishedLocal) {
            if (safeIndex < scenarios.lastIndex) {
                index = safeIndex + 1
            } else {
                finishedLocal = true
                val result = LevelScoring.pitchBuilder(scenarios.size, wrongTries)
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
            text = "SCENARIO ${safeIndex + 1} OF ${scenarios.size}",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = if (solved) "Great choice!" else "Choose one",
            containerColor = if (solved) palette.successContainer else palette.brandPrimarySoft,
            contentColor = if (solved) palette.onSuccessContainer else palette.brandPrimary
        )
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("REAL-LIFE SCENARIO")
        Text(
            text = scenario.first,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { optionIndex, choice ->
            val isWrong = optionIndex in wrongIndices
            val tone = when {
                solved && choice.correct -> OptionTone.CORRECT
                solved -> OptionTone.MUTED
                isWrong -> OptionTone.WRONG
                else -> OptionTone.NEUTRAL
            }
            val clickable = !solved && !isWrong
            OptionCard(
                text = choice.text,
                tone = tone,
                onClick = if (clickable) ({ choose(optionIndex) }) else null,
                trailing = if (solved && choice.correct) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.success,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }

    if (!solved && wrongIndices.isNotEmpty()) {
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.warningContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Not quite — try another line. Friendly and natural wins.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onWarningContainer
            )
        }
    }

    if (solved) {
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.successContainer,
            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SectionLabel("WHY IT WORKS", color = palette.onSuccessContainer)
                Text(
                    text = scenario.second.ifBlank { "Warm, natural openers make it easy for the other person to reply." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSuccessContainer
                )
            }
        }
    }

    FutureYouPrimaryButton(
        text = when {
            !solved -> "PICK THE BEST OPENER"
            isLast -> "FINISH ->"
            else -> "NEXT SCENARIO ->"
        },
        onClick = advance,
        enabled = solved,
        modifier = Modifier.fillMaxWidth()
    )
}

/* ------------------------------------------------------------------ */
/* 12. Listen Like a Pro (listening_quiz)                             */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionListeningQuizStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {},
    audio: KivoAudioManager? = null
) {
    val palette = FutureYouThemeTokens.colors
    val clips = remember(level.id) { level.game.challenges.map { parsePair(it, "||") } }
    val optionGroups = remember(level.id) { level.game.choices.chunked(3) }
    if (clips.isEmpty() || optionGroups.isEmpty()) {
        MissionSimpleCompleteStage(onFinish)
        return
    }

    val isSpeaking = audio?.isSpeaking == true

    var index by remember(level.id) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, clips.lastIndex)
    val clip = clips[safeIndex]
    val options = optionGroups.getOrElse(safeIndex) { emptyList() }
    var solved by remember(level.id, safeIndex) { mutableStateOf(false) }
    var wrongIndices by remember(level.id, safeIndex) { mutableStateOf(setOf<Int>()) }
    var wrongCount by remember(level.id) { mutableIntStateOf(0) }
    var firstTryCorrect by remember(level.id) { mutableIntStateOf(0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }
    val isLast = safeIndex == clips.lastIndex

    ReportStep(safeIndex + 1, clips.size, onStep)

    LaunchedEffect(safeIndex) {
        onHint("Listen for what the speaker really needs")
        audio?.playLevelVoice(level.voiceAssetPath, level.level)
    }

    val choose: (Int) -> Unit = { optionIndex ->
        if (!solved) {
            val choice = options.getOrNull(optionIndex)
            if (choice != null && optionIndex !in wrongIndices) {
                if (choice.correct) {
                    solved = true
                    if (wrongIndices.isEmpty()) firstTryCorrect += 1
                    onAnswer(true)
                    onHint(clip.second.ifBlank { "That reply shows you really listened" })
                } else {
                    wrongIndices = wrongIndices + optionIndex
                    wrongCount += 1
                    onAnswer(false)
                    onHint("That misses what they need — try again")
                }
            }
        }
    }

    val advance: () -> Unit = {
        if (solved && !finishedLocal) {
            if (safeIndex < clips.lastIndex) {
                index = safeIndex + 1
            } else {
                finishedLocal = true
                val result = LevelScoring.quiz(firstTryCorrect, clips.size, wrongCount, "Replies")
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
            text = "CLIP ${safeIndex + 1} OF ${clips.size}",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = when {
                isSpeaking -> "Playing audio…"
                solved -> "Great listening!"
                else -> "Audio + transcript"
            },
            containerColor = when {
                isSpeaking -> palette.warningContainer
                solved -> palette.successContainer
                else -> palette.brandPrimarySoft
            },
            contentColor = when {
                isSpeaking -> palette.onWarningContainer
                solved -> palette.onSuccessContainer
                else -> palette.brandPrimary
            }
        )
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("CLIP TRANSCRIPT — ALWAYS AVAILABLE")
        Text(
            text = "“${clip.first}”",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
        FutureYouSecondaryButton(
            text = if (isSpeaking) "STOP AUDIO" else "PLAY CLIP AGAIN",
            leadingIcon = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
            onClick = {
                if (isSpeaking) {
                    audio?.stopVoice()
                } else {
                    audio?.playLevelVoice(level.voiceAssetPath, level.level)
                }
            },
            height = 48.dp,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Audio unavailable? Read the transcript — it always works.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText
        )
    }

    SectionLabel("WHAT DOES THE SPEAKER NEED?")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { optionIndex, choice ->
            val isWrong = optionIndex in wrongIndices
            val tone = when {
                solved && choice.correct -> OptionTone.CORRECT
                solved -> OptionTone.MUTED
                isWrong -> OptionTone.WRONG
                else -> OptionTone.NEUTRAL
            }
            val clickable = !solved && !isWrong
            OptionCard(
                text = choice.text,
                tone = tone,
                onClick = if (clickable) ({ choose(optionIndex) }) else null,
                trailing = if (solved && choice.correct) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.success,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }

    if (!solved && wrongIndices.isNotEmpty()) {
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.warningContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Not quite — that reply misses what they need. Try again.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onWarningContainer
            )
        }
    }

    if (solved) {
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.successContainer,
            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SectionLabel("WHY IT WORKS", color = palette.onSuccessContainer)
                Text(
                    text = clip.second.ifBlank { "That reply shows you heard what the speaker needs." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSuccessContainer
                )
            }
        }
    }

    FutureYouPrimaryButton(
        text = when {
            !solved -> "PICK THE BEST REPLY"
            isLast -> "FINISH ->"
            else -> "NEXT CLIP ->"
        },
        onClick = advance,
        enabled = solved,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun MissionSimpleCompleteStage(onFinish: MissionFinish) {
    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("READY TO FINISH")
        Text(
            text = "You have completed every part of this mission. Tap below to see your score.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    FutureYouPrimaryButton(
        text = "FINISH ->",
        onClick = {
            val result = LevelScoring.emptyPractice()
            onFinish(result.score, result.metrics)
        },
        modifier = Modifier.fillMaxWidth()
    )
}
