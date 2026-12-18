package com.yash.futureyou.presentation.recording

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouBottomSheet
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import kotlinx.coroutines.delay
import java.util.Locale

enum class RecordingState {
    READY, RECORDING, PAUSED, DONE
}

@Composable
fun RecordingScreen(
    onComplete: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: RecordingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var showPermissionSheet by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    var recordingState by remember { mutableStateOf(RecordingState.READY) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }
    var liveLevel by remember { mutableFloatStateOf(0f) }
    val waveBars = remember { mutableStateListOf<Float>().apply { repeat(17) { add(0.08f) } } }

    val prompts by viewModel.prompts.collectAsStateWithLifecycle()
    val promptIndex by viewModel.currentPromptIndex.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val currentPrompt = remember(prompts, promptIndex) {
        if (prompts.isNotEmpty()) prompts[promptIndex % prompts.size] else viewModel.getCurrentPrompt()
    }
    val currentCategory = remember(currentPrompt) { viewModel.getCurrentCategory() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        permissionDenied = !granted
        if (granted && viewModel.startCapture()) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            elapsedSeconds = 0
            recordingState = RecordingState.RECORDING
        }
    }

    // Timer loop
    LaunchedEffect(recordingState) {
        while (recordingState == RecordingState.RECORDING) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    // Real MediaRecorder amplitude sampling loop
    LaunchedEffect(recordingState) {
        while (recordingState == RecordingState.RECORDING) {
            val amp = viewModel.getCurrentAmplitude()
            liveLevel = amp
            waveBars.removeAt(0)
            waveBars.add(amp.coerceIn(0.08f, 1f))
            delay(95L)
        }
        if (recordingState != RecordingState.RECORDING) {
            liveLevel = 0f
        }
    }

    // Clean up only uncommitted active recording on screen disposal
    DisposableEffect(Unit) {
        onDispose {
            if (!isSaving && (recordingState == RecordingState.RECORDING || recordingState == RecordingState.PAUSED)) {
                viewModel.cancelCapture()
            }
        }
    }

    val attemptClose = {
        if (recordingState == RecordingState.READY) {
            viewModel.cancelCapture()
            onCancel()
        } else {
            showDiscardDialog = true
        }
    }

    BackHandler(enabled = recordingState != RecordingState.READY) {
        showDiscardDialog = true
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard this recording?") },
            text = { Text("Your current take has not been saved yet. If you leave now, the temporary audio clip will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    viewModel.cancelCapture()
                    recordingState = RecordingState.READY
                    elapsedSeconds = 0
                    onCancel()
                }) {
                    Text("Discard", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep recording")
                }
            }
        )
    }

    if (showPermissionSheet) {
        FutureYouBottomSheet(
            onDismiss = { showPermissionSheet = false },
            title = "Microphone access"
        ) {
            Text(
                text = "The Future You records your voice only when you tap Start. Audio stays in private app storage until you sync it for AI speech feedback, and you can delete any recording at any time.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedText
            )
            FutureYouPrimaryButton(
                text = "Allow microphone",
                leadingIcon = Icons.Rounded.Mic,
                onClick = {
                    showPermissionSheet = false
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            )
            FutureYouSecondaryButton(
                text = "Not now",
                onClick = { showPermissionSheet = false }
            )
        }
    }

    val companionMood = when (recordingState) {
        RecordingState.READY -> CompanionMood.WELCOMING
        RecordingState.RECORDING -> CompanionMood.LISTENING
        RecordingState.PAUSED -> CompanionMood.PAUSED
        RecordingState.DONE -> CompanionMood.CELEBRATING
    }

    val haloPulse by if (animationsEnabled && recordingState == RecordingState.RECORDING) {
        rememberInfiniteTransition(label = "rec_pulse").animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val animatedRingScale by animateFloatAsState(
        targetValue = if (recordingState == RecordingState.RECORDING) 1f + liveLevel * 0.08f else 1f,
        animationSpec = tween(110),
        label = "ring_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.recordingStageGradient)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.smPlus),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusChip(
                    label = currentCategory,
                    containerColor = palette.brandPrimarySoft,
                    contentColor = MaterialTheme.colorScheme.primary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    if (recordingState == RecordingState.READY) {
                        Surface(
                            shape = AppShapes.Pill,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.nextPrompt()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Next prompt",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    FutureYouIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close recording screen",
                        onClick = attemptClose,
                        size = 44.dp
                    )
                }
            }

            // Prompt Card
            AnimatedCard(
                shape = AppShapes.CardHero,
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.mdPlus, vertical = AppSpacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when (recordingState) {
                            RecordingState.READY -> "Your prompt"
                            RecordingState.RECORDING -> "Speaking on"
                            RecordingState.PAUSED -> "Paused on"
                            RecordingState.DONE -> "Reflection captured"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedText
                    )
                    AnimatedContent(
                        targetState = currentPrompt,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "prompt_swap"
                    ) { prompt ->
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Centerpiece Companion + Circular Timer Stage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                CompanionCharacter(
                    mood = companionMood,
                    size = 86.dp,
                    audioLevel = liveLevel
                )

                Box(
                    modifier = Modifier.size(230.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.outlineVariant
                    val activeColor = when (recordingState) {
                        RecordingState.RECORDING -> primaryColor
                        RecordingState.PAUSED -> palette.warning
                        RecordingState.DONE -> palette.success
                        RecordingState.READY -> primaryColor.copy(alpha = 0.35f)
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val baseR = size.minDimension / 2f - 16.dp.toPx()

                        // Subtle outer reactive halo
                        if (recordingState == RecordingState.RECORDING) {
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.14f + liveLevel * 0.14f),
                                radius = (baseR + 12.dp.toPx()) * animatedRingScale,
                                center = Offset(cx, cy)
                            )
                        }

                        // Soft stage disc
                        drawCircle(
                            color = if (palette.isDark) Color(0xFF1A2022) else Color.White,
                            radius = baseR,
                            center = Offset(cx, cy)
                        )

                        // Border track ring
                        drawCircle(
                            color = if (recordingState == RecordingState.READY) trackColor else activeColor,
                            radius = baseR,
                            center = Offset(cx, cy),
                            style = Stroke(width = if (recordingState == RecordingState.RECORDING) 5.dp.toPx() else 3.dp.toPx())
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        // State indicator pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .background(
                                    color = when (recordingState) {
                                        RecordingState.RECORDING -> palette.destructiveContainer
                                        RecordingState.PAUSED -> palette.warningContainer
                                        RecordingState.DONE -> palette.successContainer
                                        RecordingState.READY -> MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    shape = AppShapes.Pill
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            when (recordingState) {
                                RecordingState.RECORDING -> {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .alpha(haloPulse)
                                            .background(palette.destructive, CircleShape)
                                    )
                                    Text(
                                        text = "Recording",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.destructive
                                    )
                                }
                                RecordingState.PAUSED -> {
                                    Text(
                                        text = "Paused",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.onWarningContainer
                                    )
                                }
                                RecordingState.DONE -> {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = palette.success,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Nice take!",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.onSuccessContainer
                                    )
                                }
                                RecordingState.READY -> {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Ready",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Large tabular timer
                        Text(
                            text = formatTime(elapsedSeconds),
                            style = NumericTextStyles.HeroTimer,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Live microphone waveform bars
                        Canvas(
                            modifier = Modifier
                                .width(132.dp)
                                .height(28.dp)
                        ) {
                            val barCount = waveBars.size
                            val barW = 4.dp.toPx()
                            val gap = (size.width - barCount * barW) / (barCount - 1).coerceAtLeast(1)
                            val activeBarColor = when (recordingState) {
                                RecordingState.RECORDING -> primaryColor
                                RecordingState.PAUSED -> palette.warning.copy(alpha = 0.65f)
                                RecordingState.DONE -> palette.success.copy(alpha = 0.7f)
                                RecordingState.READY -> trackColor
                            }
                            waveBars.forEachIndexed { idx, level ->
                                val barH = (size.height * level.coerceIn(0.14f, 1f)).coerceAtLeast(4.dp.toPx())
                                drawRoundRect(
                                    color = activeBarColor,
                                    topLeft = Offset(idx * (barW + gap), (size.height - barH) / 2f),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barW, barW)
                                )
                            }
                        }
                    }
                }

                // Inline permission / error recovery feedback
                if (permissionDenied) {
                    AnimatedCard(
                        containerColor = palette.destructiveContainer,
                        borderColor = palette.destructive.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Microphone permission denied.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.destructive,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }) {
                                Text("Settings", color = palette.destructive)
                            }
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.destructive,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // State-specific controls
            AnimatedContent(
                targetState = recordingState,
                transitionSpec = {
                    fadeIn(MotionTokens.stateTween(220)) togetherWith fadeOut(MotionTokens.stateTween(160))
                },
                label = "recording_controls",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.sm)
            ) { state ->
                when (state) {
                    RecordingState.READY -> {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            FutureYouPrimaryButton(
                                text = "Start recording",
                                leadingIcon = Icons.Rounded.Mic,
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    hasAudioPermission = granted
                                    if (granted) {
                                        if (viewModel.startCapture()) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            elapsedSeconds = 0
                                            recordingState = RecordingState.RECORDING
                                        }
                                    } else {
                                        showPermissionSheet = true
                                    }
                                }
                            )
                            Text(
                                text = "Saved privately on device first. Pause or stop anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    RecordingState.RECORDING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                        ) {
                            FutureYouSecondaryButton(
                                text = "Stop",
                                leadingIcon = Icons.Rounded.Stop,
                                isDestructive = true,
                                height = AppSpacing.ctaHeight,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.stopCapture()
                                    recordingState = RecordingState.DONE
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FutureYouPrimaryButton(
                                text = "Pause",
                                leadingIcon = Icons.Rounded.Pause,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.pauseCapture()
                                    recordingState = RecordingState.PAUSED
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    RecordingState.PAUSED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                        ) {
                            FutureYouSecondaryButton(
                                text = "Finish",
                                leadingIcon = Icons.Rounded.Stop,
                                height = AppSpacing.ctaHeight,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.stopCapture()
                                    recordingState = RecordingState.DONE
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FutureYouPrimaryButton(
                                text = "Resume",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.resumeCapture()
                                    recordingState = RecordingState.RECORDING
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    RecordingState.DONE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
                            FutureYouPrimaryButton(
                                text = if (isSaving) "Saving..." else "Save reflection",
                                enabled = !isSaving,
                                leadingIcon = Icons.Rounded.CheckCircle,
                                onClick = {
                                    isSaving = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.saveCapturedRecording(elapsedSeconds) { savedId ->
                                        onComplete(savedId)
                                    }
                                }
                            )
                            FutureYouSecondaryButton(
                                text = "Retake",
                                enabled = !isSaving,
                                leadingIcon = Icons.Rounded.Refresh,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.cancelCapture()
                                    elapsedSeconds = 0
                                    waveBars.indices.forEach { waveBars[it] = 0.08f }
                                    recordingState = RecordingState.READY
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatTime(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
