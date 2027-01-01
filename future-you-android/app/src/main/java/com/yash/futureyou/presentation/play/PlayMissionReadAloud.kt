@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yash.futureyou.presentation.play

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import kotlin.math.roundToInt

/**
 * Level 3 — Read Out Loud.
 *
 * Uses Android's on-device SpeechRecognizer when available and permitted. Every failure path
 * (no recognizer, offline/network error, denied mic permission) shows a friendly message and
 * keeps RETRY + manual "I Read It" -> "NEXT ->" available so the mission never blocks.
 */
@Composable
internal fun MissionReadAloudStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val sentences = remember(level.id) {
        level.game.phrases.filter { it.isNotBlank() }.ifEmpty { listOf(level.prompt) }
    }
    val totalSentences = sentences.size

    var index by remember(level.id) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, sentences.lastIndex)
    val sentence = sentences[safeIndex]
    val targetTokens = remember(sentence) { splitWords(sentence) }

    var listening by remember(level.id) { mutableStateOf(false) }
    var hasResult by remember(level.id) { mutableStateOf(false) }
    var manualUsed by remember(level.id) { mutableStateOf(false) }
    var resultText by remember(level.id) { mutableStateOf<String?>(null) }
    var partialText by remember(level.id) { mutableStateOf("") }
    var matchedIndices by remember(level.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var sentenceScore by remember(level.id) { mutableIntStateOf(0) }
    var speechError by remember(level.id) { mutableStateOf<String?>(null) }
    var latestHeard by remember(level.id) { mutableStateOf<String?>(null) }
    var rmsLevel by remember(level.id) { mutableFloatStateOf(0f) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingStart by remember { mutableStateOf(false) }
    val sentenceScores = remember(level.id) { mutableStateListOf<Int>() }
    var totalTargetWords by remember(level.id) { mutableIntStateOf(0) }
    var totalMatchedWords by remember(level.id) { mutableIntStateOf(0) }
    var micScoredSentences by remember(level.id) { mutableIntStateOf(0) }
    var manualSentences by remember(level.id) { mutableIntStateOf(0) }

    val speechSetup = remember(context, level.id) {
        createPreferredSpeechRecognizer(context)
    }
    val recognizer = speechSetup.recognizer
    val usesCloudFallback = speechSetup.usesCloudFallback

    val listener = remember(recognizer) {
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                speechError = null
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = (rmsdB / 10f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                rmsLevel = 0f
            }

            override fun onError(error: Int) {
                if (!listening) return
                listening = false
                rmsLevel = 0f
                speechError = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is needed for speech. Tap RETRY to allow it, or I Read It to continue."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER ->
                        "Speech service is offline right now. Tap RETRY, or I Read It to continue."
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "Didn't catch that clearly. Tap RETRY, or I Read It to continue."
                    else ->
                        "Speech recognition isn't available right now. Tap RETRY, or I Read It to continue."
                }
            }

            override fun onResults(results: Bundle?) {
                if (!listening) return
                listening = false
                rmsLevel = 0f
                val heard = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (heard.isBlank()) {
                    speechError = "Didn't catch that clearly. Tap RETRY, or I Read It to continue."
                } else {
                    latestHeard = heard
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!listening) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) partialText = partial
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
    }

    DisposableEffect(recognizer) {
        if (recognizer != null) {
            runCatching { recognizer.setRecognitionListener(listener) }
        }
        onDispose {
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) {
            pendingStart = true
            speechError = null
        } else {
            pendingStart = false
            speechError = "Microphone permission is off. Tap RETRY to allow it, or I Read It to continue."
        }
    }

    val resetAttempt: () -> Unit = {
        hasResult = false
        manualUsed = false
        resultText = null
        partialText = ""
        matchedIndices = emptySet()
        sentenceScore = 0
        latestHeard = null
        speechError = null
        rmsLevel = 0f
    }

    val beginListening: () -> Unit = {
        val rec = recognizer
        if (rec == null) {
            resetAttempt()
            speechError = "Speech recognition isn't available on this device. Tap I Read It to continue."
        } else if (!permissionGranted) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            resetAttempt()
            runCatching {
                rec.startListening(preferredSpeechIntent(context))
            }.onSuccess {
                listening = true
            }.onFailure {
                listening = false
                speechError = "Speech service couldn't start. Tap RETRY, or I Read It to continue."
            }
        }
    }

    LaunchedEffect(pendingStart, permissionGranted) {
        if (pendingStart && permissionGranted) {
            pendingStart = false
            beginListening()
        }
    }

    LaunchedEffect(safeIndex) {
        onHint(if (safeIndex == 0) "Tap speak, read, and match words" else "Read this sentence slowly and clearly")
    }

    LaunchedEffect(speechError) {
        if (speechError != null) {
            onHint("Mic or speech trouble — try I Read It")
        }
    }

    LaunchedEffect(latestHeard) {
        val heard = latestHeard ?: return@LaunchedEffect
        if (hasResult) {
            latestHeard = null
            return@LaunchedEffect
        }
        val spokenWords = tokenizeWords(heard)
        val matched = matchedTargetIndices(targetTokens, spokenWords)
        val ratio = if (targetTokens.isEmpty()) 1.0 else matched.size.toDouble() / targetTokens.size.toDouble()
        // Recognition completes the sentence with partial credit; manual "I Read It" is always 100.
        val score = (50.0 + 50.0 * ratio).roundToInt().coerceIn(50, 100)
        matchedIndices = matched
        resultText = heard
        sentenceScore = score
        manualUsed = false
        hasResult = true
        listening = false
        partialText = ""
        speechError = null
        rmsLevel = 0f
        latestHeard = null
        onHint(
            if (ratio >= 0.8) "Great reading — clear and steady" else "Nice try — tap RETRY or NEXT ->"
        )
    }

    val markManual: () -> Unit = {
        runCatching { recognizer?.cancel() }
        listening = false
        pendingStart = false
        speechError = null
        partialText = ""
        rmsLevel = 0f
        latestHeard = null
        manualUsed = true
        resultText = null
        matchedIndices = emptySet()
        sentenceScore = 0
        hasResult = true
        onHint("Self-Check marked — not mic-verified")
    }

    val advanceOrFinish: () -> Unit = {
        if (hasResult) {
            val isManual = manualUsed
            // Only microphone-verified sentences contribute to word accuracy. Manual "I Read It"
            // completions are tracked separately so they can never inflate the speech score.
            val updatedMatched = totalMatchedWords + if (isManual) 0 else matchedIndices.size
            val updatedTarget = totalTargetWords + if (isManual) 0 else targetTokens.size
            val updatedMicCount = micScoredSentences + if (isManual) 0 else 1
            val updatedManualCount = manualSentences + if (isManual) 1 else 0
            totalMatchedWords = updatedMatched
            totalTargetWords = updatedTarget
            micScoredSentences = updatedMicCount
            manualSentences = updatedManualCount
            sentenceScores.add(if (isManual) 0 else sentenceScore)
            if (safeIndex < sentences.lastIndex) {
                runCatching { recognizer?.cancel() }
                resetAttempt()
                listening = false
                pendingStart = false
                index = safeIndex + 1
            } else {
                val result = LevelScoring.readAloud(
                    micMatchedWords = updatedMatched,
                    micTotalWords = updatedTarget,
                    micVerifiedCount = updatedMicCount,
                    manualCount = updatedManualCount,
                    totalSentences = totalSentences,
                    unlockThreshold = level.unlockAfterScore
                )
                onFinish(result.score, result.metrics)
            }
        }
    }

    ReportStep(safeIndex + 1, totalSentences, onStep)

    val isLastSentence = safeIndex == sentences.lastIndex
    val micReady = recognizer != null && permissionGranted

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillLabel(
            text = "SENTENCE ${safeIndex + 1} OF $totalSentences",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        PillLabel(
            text = when {
                listening -> "LISTENING…"
                hasResult -> if (manualUsed) "SELF-CHECK" else "CHECKED"
                micReady -> "MIC READY"
                else -> "MIC OPTIONAL"
            },
            containerColor = when {
                listening -> palette.warningContainer
                hasResult -> palette.successContainer
                else -> palette.brandPrimarySoft
            },
            contentColor = when {
                listening -> palette.onWarningContainer
                hasResult -> palette.onSuccessContainer
                else -> palette.brandPrimary
            }
        )
    }

    StageCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("READ THIS OUT LOUD")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            targetTokens.forEachIndexed { tokenIndex, token ->
                val isMatched = tokenIndex in matchedIndices
                val isMicResult = hasResult && !manualUsed
                val container = when {
                    isMicResult && isMatched -> palette.successContainer
                    isMicResult && !isMatched -> palette.warningContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                val border = when {
                    isMicResult && isMatched -> palette.success
                    isMicResult && !isMatched -> palette.warning
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                val contentColor = when {
                    isMicResult && isMatched -> palette.onSuccessContainer
                    isMicResult && !isMatched -> palette.onWarningContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    shape = AppShapes.Pill,
                    color = container,
                    border = BorderStroke(1.dp, border)
                ) {
                    Text(
                        text = token,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = contentColor
                    )
                }
            }
        }
        if (listening) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = palette.brandPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = partialText.ifBlank { "Listening… start reading now" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText
                )
            }
        }
    }

    speechError?.let { message ->
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.warningContainer,
            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = palette.onWarningContainer,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onWarningContainer
                    )
                    Text(
                        text = "You can always finish with I Read It — the mic is optional.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onWarningContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }

    if (hasResult) {
        val resultColor = if (manualUsed) palette.infoContainer else palette.successContainer
        val resultContent = if (manualUsed) palette.onInfoContainer else palette.onSuccessContainer
        Surface(
            shape = AppShapes.OptionRow,
            color = resultColor,
            border = BorderStroke(1.dp, resultContent.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (manualUsed) {
                        "Self-Check — marked as read (not mic-verified)."
                    } else {
                        "Matched ${matchedIndices.size} of ${targetTokens.size} words · $sentenceScore%"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = resultContent
                )
                if (manualUsed) {
                    Text(
                        text = "Manual completion doesn't count toward mic accuracy and caps this run below 3 stars.",
                        style = MaterialTheme.typography.bodySmall,
                        color = resultContent.copy(alpha = 0.85f)
                    )
                }
                if (!manualUsed && !resultText.isNullOrBlank()) {
                    Text(
                        text = "Heard: “$resultText”",
                        style = MaterialTheme.typography.bodySmall,
                        color = resultContent.copy(alpha = 0.9f)
                    )
                }
                if (!manualUsed) {
                    Text(
                        text = "Green = matched, amber = missed. Tap RETRY to beat it, or continue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = resultContent.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }

    if (!hasResult && speechError == null && !listening) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (micReady) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = null,
                tint = palette.mutedText,
                modifier = Modifier.padding(end = 6.dp).size(16.dp)
            )
            Text(
                text = if (micReady) {
                    "Reading slows your speech and builds confidence."
                } else {
                    "Mic is optional — tap I Read It anytime to continue."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )
        }
    }

    if (usesCloudFallback && recognizer != null) {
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
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = palette.onInfoContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = CLOUD_SPEECH_PRIVACY_NOTICE,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onInfoContainer
                )
            }
        }
    }

    when {
        hasResult -> FutureYouPrimaryButton(
            text = if (isLastSentence) "FINISH ->" else "NEXT ->",
            onClick = advanceOrFinish,
            modifier = Modifier.fillMaxWidth()
        )
        listening -> FutureYouPrimaryButton(
            text = "STOP & CHECK",
            leadingIcon = Icons.Rounded.Mic,
            onClick = {
                onHint("Checking what you said…")
                runCatching { recognizer?.stopListening() }
            },
            modifier = Modifier.fillMaxWidth()
        )
        speechError != null -> FutureYouPrimaryButton(
            text = "I Read It",
            onClick = markManual,
            modifier = Modifier.fillMaxWidth()
        )
        else -> FutureYouPrimaryButton(
            text = "TAP TO SPEAK",
            leadingIcon = Icons.Rounded.Mic,
            onClick = beginListening,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FutureYouSecondaryButton(
            text = "RETRY",
            onClick = {
                pendingStart = false
                resetAttempt()
                beginListening()
            },
            enabled = !listening,
            height = 48.dp,
            modifier = Modifier.weight(1f)
        )
        if (!hasResult && speechError == null) {
            FutureYouSecondaryButton(
                text = "I Read It",
                onClick = markManual,
                height = 48.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
