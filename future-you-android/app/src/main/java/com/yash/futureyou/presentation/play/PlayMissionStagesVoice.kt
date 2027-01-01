@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yash.futureyou.presentation.play

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.yash.futureyou.audio.KivoAudioManager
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
/* 9. Eye Contact & Body Language (posture_hold — guided self-check)  */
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
            onHint("Completed 20s posture self-check")
            delay(700L)
            val result = LevelScoring.postureHold(elapsed, totalSeconds)
            onFinish(result.score, result.metrics)
        }
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PillLabel(
            text = "GUIDED POSTURE & GAZE TIMER",
            containerColor = palette.infoContainer,
            contentColor = palette.onInfoContainer
        )
        StatusChip(
            label = if (completed) "SELF-CHECK COMPLETE" else "SELF-CHECK MODE",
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

    Text(
        text = if (completed) {
            "Completed 20s posture self-check"
        } else {
            "Guided Posture & Gaze Timer · Self-Check Mode — no automated posture or gaze tracking."
        },
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (completed) FontWeight.SemiBold else FontWeight.Normal),
        color = if (completed) palette.success else palette.mutedText,
        textAlign = TextAlign.Center
    )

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
        text = if (showCamera && cameraGranted) "CAMERA MIRROR ON" else "CAMERA MIRROR (OPTIONAL)",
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
        text = "Camera is optional — it's just a mirror for your self-check; no tracking. The guided timer works on its own.",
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
    onFinish: MissionFinish,
    audio: KivoAudioManager? = null
) {
    val paceMode = remember(level.id) {
        level.game.emotions.getOrNull(1)?.contains("GOOD", ignoreCase = true) == true
    }
    if (paceMode) {
        MissionSteadyPaceStage(level, onStep, onHint, onFinish, audio)
    } else {
        MissionVoiceStylesStage(level, onStep, onHint, onFinish, audio)
    }
}

@Composable
private fun MissionVoiceStylesStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    audio: KivoAudioManager? = null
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
            onClick = {
                audio?.stopVoice()
                speaking = true
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MissionSteadyPaceStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    audio: KivoAudioManager? = null
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val paragraph = remember(level.id) {
        level.game.prompt?.takeIf { it.isNotBlank() } ?: level.prompt
    }
    val paragraphWordCount = remember(paragraph) { LevelScoring.wordCount(paragraph) }
    val maxSeconds = 30.0
    var started by remember(level.id) { mutableStateOf(false) }
    var running by remember(level.id) { mutableStateOf(false) }
    var elapsed by remember(level.id) { mutableStateOf(0.0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }
    var activeSpeechSeconds by remember(level.id) { mutableStateOf(0.0) }
    var recognizedWordsFinal by remember(level.id) { mutableIntStateOf(0) }
    var partialTranscript by remember(level.id) { mutableStateOf("") }
    var speechUnavailable by remember(level.id) { mutableStateOf(false) }
    var speechUsed by remember(level.id) { mutableStateOf(false) }
    var speechListening by remember(level.id) { mutableStateOf(false) }
    var speechError by remember(level.id) { mutableStateOf<String?>(null) }
    var lastVoiceAtMs by remember(level.id) { mutableLongStateOf(0L) }
    var rmsActive by remember(level.id) { mutableStateOf(false) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val speechSetup = remember(context, level.id) {
        createPreferredSpeechRecognizer(context)
    }
    val recognizer = speechSetup.recognizer
    val usesCloudFallback = speechSetup.usesCloudFallback

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (!granted) {
            speechError = "Microphone permission is off — this run uses Self-Assessment (Timer Guide)."
        }
    }

    val listener = remember(recognizer) {
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                speechError = null
                speechUsed = true
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                val active = rmsdB > 1f
                rmsActive = active
                if (active) lastVoiceAtMs = SystemClock.elapsedRealtime()
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                rmsActive = false
            }

            override fun onError(error: Int) {
                speechListening = false
                rmsActive = false
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        val pending = LevelScoring.wordCount(partialTranscript)
                        if (pending > 0) recognizedWordsFinal += pending
                        partialTranscript = ""
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        speechUnavailable = true
                        speechError = "Microphone permission is off — this run uses Self-Assessment (Timer Guide)."
                    }
                    else -> {
                        speechUnavailable = true
                        speechError = "Speech check unavailable — this run uses Self-Assessment (Timer Guide)."
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                speechListening = false
                rmsActive = false
                val heard = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                val finalWords = LevelScoring.wordCount(heard)
                if (finalWords > 0) {
                    recognizedWordsFinal += finalWords
                    speechUsed = true
                } else if (partialTranscript.isNotBlank()) {
                    recognizedWordsFinal += LevelScoring.wordCount(partialTranscript)
                }
                partialTranscript = ""
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    partialTranscript = partial
                    speechUsed = true
                }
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

    val finishPace: (Double) -> Unit = { seconds ->
        if (!finishedLocal) {
            finishedLocal = true
            running = false
            speechListening = false
            val recognized = recognizedWordsFinal + LevelScoring.wordCount(partialTranscript)
            val verified = speechUsed && !speechUnavailable
            val result = LevelScoring.steadyPace(
                paragraphWords = paragraphWordCount,
                elapsedSeconds = seconds,
                recognizedWords = if (verified) recognized else null,
                activeSpeechSeconds = if (verified) activeSpeechSeconds else null,
                micVerified = verified,
                unlockThreshold = level.unlockAfterScore
            )
            runCatching { recognizer?.cancel() }
            onFinish(result.score, result.metrics)
        }
    }

    ReportStep(1, 1, onStep)

    LaunchedEffect(level.id) {
        onHint("Read clearly and aim for the green zone")
    }

    LaunchedEffect(running, speechListening, speechUnavailable, permissionGranted, recognizer) {
        if (!running || finishedLocal || recognizer == null || !permissionGranted || speechUnavailable) {
            return@LaunchedEffect
        }
        if (speechListening) return@LaunchedEffect
        delay(350L)
        if (!running || finishedLocal || !permissionGranted || speechUnavailable || speechListening) {
            return@LaunchedEffect
        }
        // Keep Kivo's narration from being captured while the user reads the paragraph.
        audio?.stopVoice()
        val startedListening = runCatching {
            recognizer.startListening(preferredSpeechIntent(context))
        }.isSuccess
        if (startedListening) {
            speechListening = true
            speechUsed = true
            speechError = null
        } else {
            speechUnavailable = true
            speechError = "Speech check couldn't start — this run uses Self-Assessment (Timer Guide)."
        }
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (running && elapsed < maxSeconds) {
            delay(100L)
            elapsed = (elapsed + 0.1).coerceAtMost(maxSeconds)
            val voiceRecently = rmsActive &&
                (SystemClock.elapsedRealtime() - lastVoiceAtMs) < 450L
            if (voiceRecently) {
                activeSpeechSeconds = (activeSpeechSeconds + 0.1).coerceAtMost(elapsed)
            }
        }
        if (running && elapsed >= maxSeconds) {
            finishPace(elapsed)
        }
    }

    val recognizedNow = recognizedWordsFinal + LevelScoring.wordCount(partialTranscript)
    val modeText = when {
        speechUnavailable -> "Self-Assessment (Timer Guide) · speech check unavailable"
        recognizer == null -> "Self-Assessment (Timer Guide) · no speech recognizer on this device"
        !permissionGranted -> "Self-Assessment (Timer Guide) · mic permission off"
        running -> "Mic-verified mode · $recognizedNow/$paragraphWordCount words · ${elapsedTenths(activeSpeechSeconds)}s active speech"
        else -> "Mic-verified mode ready · $paragraphWordCount words · target 15–20s"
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

    Text(
        text = modeText,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelSmall,
        color = if (speechUnavailable || recognizer == null || !permissionGranted) palette.mutedText else palette.brandPrimary,
        textAlign = TextAlign.Center
    )

    if (started) {
        Text(
            text = "Target: 15–20 seconds — your time: ${elapsedTenths(elapsed)}s",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelMedium,
            color = if (elapsed >= 15.0 && elapsed <= 20.0) palette.success else palette.mutedText,
            textAlign = TextAlign.Center
        )
    }

    speechError?.let { message ->
        Surface(
            shape = AppShapes.OptionRow,
            color = palette.warningContainer,
            border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = palette.onWarningContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onWarningContainer
                )
            }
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
                activeSpeechSeconds = 0.0
                recognizedWordsFinal = 0
                partialTranscript = ""
                speechUsed = false
                speechUnavailable = false
                speechListening = false
                speechError = null
                rmsActive = false
                finishedLocal = false
                running = true
                if (recognizer != null && !permissionGranted) {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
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

private enum class CurveballPhase { BREATH, QUESTION, ANSWERING, SILENT_RETRY }

private const val CURVEBALL_SILENT_PROMPT =
    "We didn't hear a spoken answer — try speaking into the mic!"

@Composable
internal fun MissionCurveballStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    audio: KivoAudioManager? = null
) {
    val palette = FutureYouThemeTokens.colors
    val question = remember(level.id) {
        level.game.topics.firstOrNull { it.isNotBlank() } ?: level.prompt
    }
    val starterHint = remember(level.id) {
        level.game.prompt?.takeIf { it.isNotBlank() } ?: "Start with: I see your point..."
    }
    val context = LocalContext.current
    var phase by remember(level.id) { mutableStateOf(CurveballPhase.BREATH) }
    var breathLeft by remember(level.id) { mutableIntStateOf(3) }
    var answerLeft by remember(level.id) { mutableStateOf(20.0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }
    var activeSpeechSeconds by remember(level.id) { mutableStateOf(0.0) }
    var micError by remember(level.id) { mutableStateOf<String?>(null) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val meter = remember(level.id) { MicActivityMeter() }

    val beginAnswer: () -> Unit = {
        finishedLocal = false
        answerLeft = 20.0
        activeSpeechSeconds = 0.0
        micError = null
        // Stop the level narration before the voice-activity meter opens the microphone.
        audio?.stopVoice()
        phase = CurveballPhase.ANSWERING
        onHint(starterHint)
    }

    val finishAnswer: (Boolean) -> Unit = { withinTime ->
        if (!finishedLocal) {
            finishedLocal = true
            val elapsedAnswer = if (withinTime) (20.0 - answerLeft).coerceAtLeast(0.0) else 20.0
            if (!LevelScoring.isSpokenAnswerVerified(0, activeSpeechSeconds)) {
                // Silent run: never submit a zero-score finish from the retry UI.
                phase = CurveballPhase.SILENT_RETRY
                onHint(CURVEBALL_SILENT_PROMPT)
            } else {
                val result = LevelScoring.curveball(
                    breathCompleted = true,
                    answeredWithinTime = withinTime,
                    answerSeconds = elapsedAnswer,
                    recognizedWords = 0,
                    activeSpeechSeconds = activeSpeechSeconds
                )
                onFinish(result.score, result.metrics)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) {
            micError = null
            if (phase == CurveballPhase.QUESTION || phase == CurveballPhase.SILENT_RETRY) {
                beginAnswer()
            }
        } else {
            micError = "Microphone permission is needed to verify your spoken answer. Tap TRY AGAIN to allow it."
        }
    }

    val step = when (phase) {
        CurveballPhase.BREATH -> 1
        CurveballPhase.QUESTION -> 2
        CurveballPhase.ANSWERING, CurveballPhase.SILENT_RETRY -> 3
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

    DisposableEffect(level.id) {
        onDispose { meter.stop() }
    }

    LaunchedEffect(phase, permissionGranted) {
        if (phase != CurveballPhase.ANSWERING || !permissionGranted) return@LaunchedEffect
        if (!meter.start()) {
            micError = "Microphone couldn't start — check mic permission and try again."
        }
        try {
            while (phase == CurveballPhase.ANSWERING) {
                if (meter.isVoiceActive) {
                    activeSpeechSeconds = (activeSpeechSeconds + 0.1).coerceAtMost(20.0)
                }
                delay(100L)
            }
        } finally {
            meter.stop()
        }
    }

    LaunchedEffect(phase) {
        if (phase != CurveballPhase.ANSWERING) return@LaunchedEffect
        while (answerLeft > 0.0 && phase == CurveballPhase.ANSWERING) {
            delay(100L)
            answerLeft = (answerLeft - 0.1).coerceAtLeast(0.0)
        }
        if (phase == CurveballPhase.ANSWERING && answerLeft <= 0.0) {
            finishAnswer(false)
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
                label = when (phase) {
                    CurveballPhase.ANSWERING -> "Answering…"
                    CurveballPhase.SILENT_RETRY -> "No speech heard"
                    else -> "Your turn"
                },
                containerColor = if (phase == CurveballPhase.SILENT_RETRY) palette.warningContainer else palette.brandPrimarySoft,
                contentColor = if (phase == CurveballPhase.SILENT_RETRY) palette.onWarningContainer else palette.brandPrimary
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

        micError?.let { message ->
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.warningContainer,
                border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = palette.onWarningContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onWarningContainer
                    )
                }
            }
        }

        when (phase) {
            CurveballPhase.ANSWERING -> {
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
                            text = "Speak your answer aloud — on-device voice check; no audio is recorded or uploaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onInfoContainer
                        )
                    }
                }
                FutureYouPrimaryButton(
                    text = "I'M DONE",
                    onClick = { finishAnswer(true) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            CurveballPhase.SILENT_RETRY -> {
                Surface(
                    shape = AppShapes.OptionRow,
                    color = palette.warningContainer,
                    border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = palette.onWarningContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = CURVEBALL_SILENT_PROMPT,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.onWarningContainer
                            )
                            Text(
                                text = "No answer was scored yet. Tap TRY AGAIN and speak your answer aloud.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onWarningContainer
                            )
                        }
                    }
                }
                FutureYouPrimaryButton(
                    text = "TRY AGAIN",
                    onClick = {
                        if (permissionGranted) {
                            beginAnswer()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> {
                FutureYouPrimaryButton(
                    text = "TAP TO ANSWER",
                    onClick = {
                        if (permissionGranted) {
                            beginAnswer()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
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
