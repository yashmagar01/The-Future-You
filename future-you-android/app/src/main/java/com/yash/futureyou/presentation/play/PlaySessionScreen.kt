package com.yash.futureyou.presentation.play

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.play.CameraMode
import com.yash.futureyou.data.play.LevelResult
import com.yash.futureyou.data.play.LevelStatus
import com.yash.futureyou.data.play.PlayLevelsData
import com.yash.futureyou.data.play.PlayScoring
import com.yash.futureyou.data.play.VoiceMeterState
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.viewmodel.PlayViewModel
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.min

private enum class PlaySessionStage { INTRO, GAME, SPEAK }

@Composable
fun PlaySessionScreen(
    levelId: String,
    onBack: () -> Unit,
    onOpenNextLevel: (String) -> Unit,
    viewModel: PlayViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val level = remember(levelId) { PlayLevelsData.findById(levelId) }
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val progressMap by viewModel.progressMap.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val leaderboardLoading by viewModel.leaderboardLoading.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()

    if (level == null) {
        AnimatedBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(AppSpacing.lg),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Level not found.", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(AppSpacing.md))
                FutureYouPrimaryButton(text = "Back to Play", onClick = onBack)
            }
        }
        return
    }

    val game = level.game
    val hasSpeakRound = game.needsMic || game.camera == CameraMode.RECORD
    val wantsVideoRecord = game.camera == CameraMode.RECORD
    val targetSeconds = game.speakSeconds.coerceIn(8, 120)
    val maxSeconds = targetSeconds + 5

    var stage by remember(level.id) { mutableStateOf(PlaySessionStage.INTRO) }
    var warmupScore by remember(level.id) { mutableIntStateOf(0) }
    var isBotSpeaking by remember(level.id) { mutableStateOf(false) }
    var submittedForSession by remember(level.id) { mutableStateOf(false) }
    val coveredChallenges = remember(level.id) { mutableStateListOf<Int>() }

    // Recording state
    var isRecording by remember(level.id) { mutableStateOf(false) }
    var capturedSeconds by remember(level.id) { mutableDoubleStateOf(0.0) }
    var voiceSeconds by remember(level.id) { mutableDoubleStateOf(0.0) }
    var voiceDetected by remember(level.id) { mutableStateOf(false) }
    var voiceMeterState by remember(level.id) { mutableStateOf(VoiceMeterState.IDLE) }
    var recordedAudioPath by remember(level.id) { mutableStateOf<String?>(null) }
    var recordedVideoPath by remember(level.id) { mutableStateOf<String?>(null) }
    var mediaError by remember(level.id) { mutableStateOf<String?>(null) }
    var isPlayingTake by remember(level.id) { mutableStateOf(false) }

    val pcmRecorder = remember(context) { PcmVoiceRecorder(context) }
    val audioPlayer = remember { PlayAudioTakePlayer() }
    val videoController = remember(context) { PlayVideoRecorderController(context) }
    val tts = remember(context) { PlayTtsSpeaker(context) }

    DisposableEffect(tts) {
        tts.onSpeakingChanged = { speaking -> isBotSpeaking = speaking }
        onDispose {
            tts.shutdown()
            pcmRecorder.releaseAndDelete()
            videoController.stopRecording()
            audioPlayer.stop()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camGranted = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (game.needsMic && !micGranted) {
            mediaError = "Microphone permission denied. Speaking-time points remain 0 for this take."
            voiceMeterState = VoiceMeterState.UNAVAILABLE
        }
        if (wantsVideoRecord && !camGranted) {
            mediaError = "Camera permission denied. You can still submit your warm-up score."
        }
    }

    LaunchedEffect(stage, isRecording) {
        if (stage == PlaySessionStage.SPEAK && isRecording) {
            while (isRecording && capturedSeconds < maxSeconds) {
                delay(200L)
                if (wantsVideoRecord) {
                    capturedSeconds = min(maxSeconds.toDouble(), capturedSeconds + 0.2)
                }
            }
            if (isRecording && capturedSeconds >= maxSeconds) {
                if (game.needsMic) {
                    recordedAudioPath = pcmRecorder.stop()
                    capturedSeconds = pcmRecorder.totalCapturedSeconds
                    voiceSeconds = pcmRecorder.detectedVoiceSeconds
                    voiceMeterState = pcmRecorder.meterState
                }
                if (wantsVideoRecord) {
                    videoController.stopRecording()
                }
                isRecording = false
            }
        }
    }

    val submitScoreNow: (Boolean) -> Unit = { skipSpeaking ->
        if (!submittedForSession) {
            submittedForSession = true
            val speakingSecs = PlayScoring.resolveSpeakingSeconds(
                needsMic = game.needsMic,
                meterState = voiceMeterState,
                detectedSeconds = voiceSeconds,
                capturedSeconds = capturedSeconds
            )
            val breakdown = PlayScoring.buildScoreBreakdown(
                level = level,
                warmup = warmupScore,
                seconds = if (skipSpeaking) 0.0 else speakingSecs,
                covered = if (skipSpeaking) 0 else coveredChallenges.size
            )
            pcmRecorder.stop()
            videoController.stopRecording()
            audioPlayer.stop()
            tts.stop()
            viewModel.submitLevelScore(
                levelId = level.id,
                score = breakdown.total,
                sessionId = "play-${level.id}-${UUID.randomUUID()}",
                breakdown = breakdown
            )
        }
    }

    val startCapture: () -> Unit = {
        mediaError = null
        audioPlayer.stop()
        isPlayingTake = false

        val requiredPerms = buildList {
            if (game.needsMic) add(Manifest.permission.RECORD_AUDIO)
            if (wantsVideoRecord) add(Manifest.permission.CAMERA)
        }
        val missing = requiredPerms.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permLauncher.launch(missing.toTypedArray())
        } else {
            capturedSeconds = 0.0
            voiceSeconds = 0.0
            recordedAudioPath = null
            recordedVideoPath = null
            if (wantsVideoRecord) {
                val started = videoController.startRecording(includeAudio = game.needsMic) { path, err ->
                    if (path != null) {
                        recordedVideoPath = path
                    } else if (!err.isNullOrBlank()) {
                        mediaError = err
                    }
                    isRecording = false
                }
                if (started) {
                    isRecording = true
                    if (game.needsMic) {
                        // Video capture owns mic audio; voice-activity meter is unavailable simultaneously
                        // so speaking points are NOT fabricated.
                        voiceMeterState = VoiceMeterState.UNAVAILABLE
                        mediaError = "Video take active. Note: live RMS voice meter pauses during video recording on Android."
                    }
                } else {
                    mediaError = "Camera recorder is not ready yet. Wait a moment and try again."
                }
            } else if (game.needsMic) {
                val ok = pcmRecorder.start(
                    onProgress = { elapsed, voice, speaking, _ ->
                        capturedSeconds = elapsed
                        voiceSeconds = voice
                        voiceDetected = speaking
                    },
                    onError = { err ->
                        mediaError = err
                        voiceMeterState = VoiceMeterState.UNAVAILABLE
                        isRecording = false
                    }
                )
                if (ok) {
                    voiceMeterState = VoiceMeterState.ACTIVE
                    isRecording = true
                }
            }
        }
    }

    val stopCapture: () -> Unit = {
        if (game.needsMic && !wantsVideoRecord) {
            recordedAudioPath = pcmRecorder.stop()
            capturedSeconds = pcmRecorder.totalCapturedSeconds
            voiceSeconds = pcmRecorder.detectedVoiceSeconds
            voiceMeterState = pcmRecorder.meterState
        }
        if (wantsVideoRecord) {
            videoController.stopRecording()
        }
        isRecording = false
    }

    val stepNum = when (stage) {
        PlaySessionStage.INTRO -> 1
        PlaySessionStage.GAME -> 2
        PlaySessionStage.SPEAK -> 3
    }

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.smPlus),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FutureYouIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Play",
                    onClick = {
                        tts.stop()
                        pcmRecorder.releaseAndDelete()
                        videoController.stopRecording()
                        audioPlayer.stop()
                        viewModel.clearLastResult()
                        onBack()
                    },
                    size = 42.dp
                )
                Row(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompanionCharacter(
                        mood = when {
                            isBotSpeaking -> CompanionMood.SPEAKING
                            isRecording -> CompanionMood.LISTENING
                            else -> CompanionMood.ENCOURAGING
                        },
                        size = 40.dp
                    )
                    Column {
                        Text(
                            text = if (stage == PlaySessionStage.INTRO) "Level ${level.level}: ${level.title}" else game.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                        Text(
                            text = "Step $stepNum of 3 · ${when (stage) { PlaySessionStage.INTRO -> "Plan"; PlaySessionStage.GAME -> "Warm-up"; PlaySessionStage.SPEAK -> "Speak & score" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.size(42.dp))
            }

            // Step indicator bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Plan", "Warm-up", if (hasSpeakRound) "Speak" else "Score").forEachIndexed { i, label ->
                    val n = i + 1
                    val active = n == stepNum
                    val done = n < stepNum
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(AppShapes.Pill)
                                .background(
                                    when {
                                        done || active -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                )
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active || done) MaterialTheme.colorScheme.onBackground else palette.mutedText
                        )
                    }
                }
            }

            // Scrollable stage body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                when (stage) {
                    PlaySessionStage.INTRO -> {
                        AnimatedCard(shape = AppShapes.CardHero) {
                            Column(
                                modifier = Modifier.padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                            ) {
                                Text(
                                    text = level.guide.confidence,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "“${level.task.instruction}”",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = palette.mutedText
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusChip(label = game.kind.label, containerColor = palette.brandPrimarySoft, contentColor = MaterialTheme.colorScheme.primary)
                                    StatusChip(label = PlayScoring.getGameCameraLabel(game), containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = palette.mutedText)
                                }
                            }
                        }

                        AnimatedCard {
                            Column(
                                modifier = Modifier.padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("STEP BY STEP", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.mutedText)
                                level.guide.steps.forEachIndexed { idx, step ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .background(palette.brandPrimarySoft, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = step,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedCard(
                            containerColor = palette.warningContainer.copy(alpha = 0.65f),
                            borderColor = palette.warning.copy(alpha = 0.25f)
                        ) {
                            Column(modifier = Modifier.padding(AppSpacing.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("EXAMPLE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.onWarningContainer)
                                Text(level.guide.example, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurface)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.success, modifier = Modifier.size(16.dp))
                            Text(
                                text = when (game.camera) {
                                    CameraMode.RECORD -> "Recorded locally on your device. Nothing is uploaded automatically."
                                    CameraMode.LIVE -> "Camera stays live for self-check only and is never recorded."
                                    CameraMode.NONE -> if (game.needsMic) "Mic only — no camera needed." else "No camera or mic needed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.success
                            )
                        }

                        FutureYouPrimaryButton(
                            text = "Play: ${game.label}",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            onClick = {
                                tts.stop()
                                stage = PlaySessionStage.GAME
                            }
                        )
                        FutureYouSecondaryButton(
                            text = if (isBotSpeaking) "Speaking instructions…" else "Hear instructions",
                            leadingIcon = Icons.Rounded.VolumeUp,
                            onClick = {
                                val text = "${game.label}. ${level.guide.confidence}. ${level.guide.steps.joinToString(". ")}"
                                tts.speak(text)
                            },
                            height = 44.dp
                        )
                    }

                    PlaySessionStage.GAME -> {
                        MiniGameStageRouter(
                            level = level,
                            onFinish = { score ->
                                warmupScore = score
                                if (!hasSpeakRound) {
                                    submitScoreNow(true)
                                } else {
                                    stage = PlaySessionStage.SPEAK
                                }
                            }
                        )
                    }

                    PlaySessionStage.SPEAK -> {
                        val previewBreakdown = PlayScoring.buildScoreBreakdown(
                            level = level,
                            warmup = warmupScore,
                            seconds = PlayScoring.resolveSpeakingSeconds(
                                needsMic = game.needsMic,
                                meterState = voiceMeterState,
                                detectedSeconds = voiceSeconds,
                                capturedSeconds = capturedSeconds
                            ),
                            covered = coveredChallenges.size
                        )

                        AnimatedCard(shape = AppShapes.CardHero) {
                            Column(
                                modifier = Modifier.padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Your turn, out loud", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text(game.prompt ?: level.task.instruction, style = MaterialTheme.typography.bodyMedium, color = palette.mutedText)
                                Text(
                                    text = if (game.needsMic) {
                                        "Target: $targetSeconds s. Speaking points only count when real voice activity is detected."
                                    } else {
                                        "Record a local take up to $targetSeconds s for self-review."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (game.phrases.isNotEmpty()) {
                            AnimatedCard {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("READ FROM HERE", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.mutedText)
                                    game.phrases.forEachIndexed { idx, line ->
                                        Text("${idx + 1}. $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }

                        if (game.challenges.isNotEmpty()) {
                            AnimatedCard {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("SUB-MISSIONS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.mutedText)
                                        Text(
                                            text = "${coveredChallenges.size}/${game.challenges.size}",
                                            style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    game.challenges.forEachIndexed { idx, ch ->
                                        val done = coveredChallenges.contains(idx)
                                        Surface(
                                            shape = AppShapes.OptionRow,
                                            color = if (done) palette.successContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(AppShapes.OptionRow)
                                                .clickable {
                                                    if (done) coveredChallenges.remove(idx) else coveredChallenges.add(idx)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = if (done) palette.success else palette.mutedText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(ch, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (wantsVideoRecord) {
                            val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (recordedVideoPath != null && !isRecording) {
                                PlayLocalVideoPlayer(
                                    videoPath = recordedVideoPath!!,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(AppShapes.Card)
                                )
                            } else if (hasCam) {
                                PlayCameraPreview(
                                    enableVideoCapture = true,
                                    recorderController = videoController,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(AppShapes.Card),
                                    onCameraError = { mediaError = it }
                                )
                            }
                        }

                        // Voice meter / recording status
                        Surface(
                            shape = AppShapes.OptionRow,
                            color = when {
                                isRecording && voiceDetected -> palette.successContainer
                                isRecording -> palette.warningContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (voiceMeterState == VoiceMeterState.UNAVAILABLE) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = if (isRecording && voiceDetected) palette.success else palette.mutedText
                                    )
                                    Text(
                                        text = when {
                                            isRecording && voiceDetected -> "Voice detected — keep going!"
                                            isRecording && game.needsMic && voiceMeterState == VoiceMeterState.ACTIVE -> "Speak louder to register voice time"
                                            isRecording -> "Recording take…"
                                            voiceMeterState == VoiceMeterState.UNAVAILABLE -> "Voice meter unavailable (0 speaking pts)"
                                            else -> "Ready to record (${"%.1f".format(capturedSeconds)}s / ${targetSeconds}s)"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "${"%.1f".format(capturedSeconds)}s",
                                    style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        mediaError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = palette.warning)
                        }

                        if (!isRecording && recordedAudioPath != null) {
                            FutureYouSecondaryButton(
                                text = if (isPlayingTake) "Stop playback" else "Play back my take",
                                leadingIcon = if (isPlayingTake) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                onClick = {
                                    if (isPlayingTake) {
                                        audioPlayer.stop()
                                        isPlayingTake = false
                                    } else {
                                        isPlayingTake = true
                                        audioPlayer.play(
                                            path = recordedAudioPath!!,
                                            onComplete = { isPlayingTake = false },
                                            onError = {
                                                isPlayingTake = false
                                                mediaError = it
                                            }
                                        )
                                    }
                                },
                                height = 44.dp
                            )
                        }

                        // Record / Stop button
                        if (isRecording) {
                            FutureYouPrimaryButton(
                                text = "Stop & keep take",
                                leadingIcon = Icons.Rounded.Stop,
                                onClick = stopCapture
                            )
                        } else {
                            FutureYouPrimaryButton(
                                text = if (recordedAudioPath != null || recordedVideoPath != null) "Re-record take" else "Start recording",
                                leadingIcon = Icons.Rounded.Mic,
                                onClick = startCapture
                            )
                            FutureYouPrimaryButton(
                                text = "Finish & score (${previewBreakdown.total} pts)",
                                onClick = { submitScoreNow(false) }
                            )
                            FutureYouSecondaryButton(
                                text = "Finish with warm-up score only",
                                onClick = { submitScoreNow(true) },
                                height = 44.dp
                            )
                        }
                    }
                }
            }
        }
    }

    lastResult?.let { result ->
        if (result.levelId == level.id) {
            LevelCompleteDialog(
                result = result,
                leaderboardCount = leaderboard.size,
                myRank = leaderboard.indexOfFirst { sessionState.userId != null && it.userId == sessionState.userId }
                    .let { if (it >= 0) it + 1 else 0 },
                leaderboardLoading = leaderboardLoading,
                onPlayAgain = {
                    viewModel.clearLastResult()
                    submittedForSession = false
                    stage = PlaySessionStage.INTRO
                    warmupScore = 0
                    coveredChallenges.clear()
                    capturedSeconds = 0.0
                    voiceSeconds = 0.0
                    voiceMeterState = VoiceMeterState.IDLE
                    recordedAudioPath = null
                    recordedVideoPath = null
                    mediaError = null
                },
                onNextLevel = {
                    val nextLevel = PlayLevelsData.findByNumber(level.level + 1)
                    viewModel.clearLastResult()
                    if (nextLevel != null) {
                        val unlocked = viewModel.statusFor(nextLevel, progressMap).status != LevelStatus.LOCKED
                        if (unlocked) onOpenNextLevel(nextLevel.id) else onBack()
                    } else {
                        onBack()
                    }
                },
                onReturnToPlay = {
                    viewModel.clearLastResult()
                    onBack()
                }
            )
        }
    }
}

@Composable
private fun LevelCompleteDialog(
    result: LevelResult,
    leaderboardCount: Int,
    myRank: Int,
    leaderboardLoading: Boolean,
    onPlayAgain: () -> Unit,
    onNextLevel: () -> Unit,
    onReturnToPlay: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val isFinalLevel = result.level.level == PlayLevelsData.allLevels.size
    val earnedBadges = remember(result.badgesEarned) {
        result.badgesEarned.mapNotNull { PlayScoring.findBadge(it) }
    }

    AlertDialog(
        onDismissRequest = onReturnToPlay,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            if (result.cleared) palette.successContainer else palette.warningContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = if (result.cleared) palette.success else palette.warning,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = if (result.cleared) "Level ${result.level.level} Complete!" else "Level ${result.level.level} Scored",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${result.score}",
                    style = NumericTextStyles.HeroScore.copy(
                        color = if (result.cleared) MaterialTheme.colorScheme.primary else palette.warning
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (i < result.stars) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Text(
                    text = "Pass benchmark: ${result.level.unlockAfterScore}+",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )

                result.breakdown?.let { bd ->
                    Surface(
                        shape = AppShapes.OptionRow,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("SCORE BREAKDOWN", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.mutedText)
                            bd.parts.forEach { part ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(part.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text(part.detail, style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                    }
                                    Text(
                                        text = "${part.points}/${part.max}",
                                        style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (result.cleared) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp))
                            Text("+${result.xpEarned} XP", style = MaterialTheme.typography.labelLarge)
                        }
                        if (!leaderboardLoading && myRank > 0) {
                            Text(
                                text = "Ranked #$myRank of $leaderboardCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.mutedText
                            )
                        }
                    }
                    earnedBadges.forEach { badge ->
                        StatusChip(
                            label = "Badge unlocked: ${badge.title}",
                            containerColor = palette.successContainer,
                            contentColor = palette.onSuccessContainer
                        )
                    }
                }

                StatusChip(
                    label = if (result.scoreSynced) "Score synced to leaderboard" else "Saved locally — pending sync",
                    containerColor = if (result.scoreSynced) palette.successContainer else palette.warningContainer,
                    contentColor = if (result.scoreSynced) palette.onSuccessContainer else palette.onWarningContainer
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                if (result.cleared && !isFinalLevel) {
                    FutureYouPrimaryButton(text = "Next Level", onClick = onNextLevel, height = 44.dp)
                } else if (!result.cleared) {
                    FutureYouPrimaryButton(text = "Try Again", onClick = onPlayAgain, height = 44.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FutureYouSecondaryButton(text = "Replay", leadingIcon = Icons.Rounded.Refresh, onClick = onPlayAgain, height = 42.dp, modifier = Modifier.weight(1f))
                    FutureYouSecondaryButton(text = "Play Home", onClick = onReturnToPlay, height = 42.dp, modifier = Modifier.weight(1f))
                }
            }
        }
    )
}
