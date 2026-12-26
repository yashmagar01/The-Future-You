package com.yash.futureyou.presentation.recording

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.R
import com.yash.futureyou.data.media.CameraCaptureErrorCodes
import com.yash.futureyou.data.media.CameraLensOption
import com.yash.futureyou.data.media.ReflectionCameraPreview
import com.yash.futureyou.data.media.VideoCaptureQuality
import com.yash.futureyou.domain.model.AudioSignalStatus
import com.yash.futureyou.domain.model.ImportSource
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouBottomSheet
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.components.defaultContentDescription
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.BrandPalette
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.MotionTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import com.yash.futureyou.presentation.play.PlayLocalVideoPlayer
import com.yash.futureyou.presentation.viewmodel.CaptureMode
import com.yash.futureyou.presentation.viewmodel.RecordingUiState
import com.yash.futureyou.presentation.viewmodel.RecordingViewModel
import com.yash.futureyou.presentation.viewmodel.ReflectionCaptureDefaults
import com.yash.futureyou.presentation.viewmodel.ReflectionCaptureStage
import java.util.Locale

private val VideoStageBackdrop = Color(0xFF0E1714)
private val VideoOverlayGlass = Color(0xB80E1714)
private val VideoOverlayText = Color(0xFFF5FBF9)
private val VideoOverlayMuted = Color(0xFFCFE0DA)
private val RecordingDotRed = Color(0xFFFF5252)

@Composable
fun RecordingScreen(
    onComplete: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: RecordingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    // lifecycle-runtime-compose is pinned to 2.7.0, so LocalLifecycleOwner comes from androidx.compose.ui.platform.
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Permission snapshot synced on resume and permission dialog return (recording state lives solely in ViewModel).
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var requestedPermissionsOnce by remember { mutableStateOf(false) }

    val refreshPermissions: (Boolean) -> Unit = { fromPromptResult ->
        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = camGranted
        hasMicPermission = micGranted
        val camPermDenied = !camGranted && (fromPromptResult || requestedPermissionsOnce) &&
            activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        val micPermDenied = !micGranted && (fromPromptResult || requestedPermissionsOnce) &&
            activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        viewModel.onPermissionsUpdated(
            hasCamera = camGranted,
            hasMic = micGranted,
            cameraDeniedPermanently = camPermDenied,
            micDeniedPermanently = micPermDenied
        )
    }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        requestedPermissionsOnce = true
        refreshPermissions(true)
    }

    val micOnlyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        requestedPermissionsOnce = true
        refreshPermissions(true)
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importVideoFromUri(uri)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(configuration.orientation) {
        @Suppress("DEPRECATION")
        val displayRotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity?.display?.rotation ?: Surface.ROTATION_0
        } else {
            activity?.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
        viewModel.updateTargetRotation(displayRotation)
    }

    // Intercept system back during active or uncommitted reflection capture so media is never silently lost.
    BackHandler(enabled = uiState.stage != ReflectionCaptureStage.READY && uiState.stage != ReflectionCaptureStage.SAVING) {
        if (uiState.stage == ReflectionCaptureStage.ERROR && uiState.previewFilePath.isNullOrBlank()) {
            viewModel.dismissError()
            onCancel()
        } else {
            viewModel.requestDiscard(leaveOnConfirm = true, onDiscardImmediately = onCancel)
        }
    }

    val attemptClose: () -> Unit = {
        if (uiState.stage == ReflectionCaptureStage.READY && uiState.previewFilePath.isNullOrBlank()) {
            onCancel()
        } else if (uiState.stage == ReflectionCaptureStage.ERROR && uiState.previewFilePath.isNullOrBlank()) {
            viewModel.dismissError()
            onCancel()
        } else if (uiState.stage != ReflectionCaptureStage.SAVING) {
            viewModel.requestDiscard(leaveOnConfirm = true, onDiscardImmediately = onCancel)
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    }

    if (uiState.showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDiscard() },
            title = { Text(stringResource(R.string.recording_video_discard_title)) },
            text = { Text(stringResource(R.string.recording_video_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val leaveAfterDiscard = uiState.leaveOnDiscardConfirm
                        viewModel.confirmDiscard {
                            if (leaveAfterDiscard) {
                                onCancel()
                            }
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(
                        stringResource(R.string.recording_video_discard_confirm),
                        color = palette.destructive
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissDiscard() },
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(stringResource(R.string.recording_video_keep))
                }
            }
        )
    }

    if (uiState.showPermissionsSheet) {
        FutureYouBottomSheet(
            onDismiss = { viewModel.dismissPermissionsSheet() },
            title = stringResource(R.string.recording_video_permission_title)
        ) {
            Text(
                text = stringResource(R.string.recording_video_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedText
            )
            Text(
                text = "Recordings stay in private app storage until you save & submit them for coaching. Video copies are also saved to Movies/future-you/.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
            FutureYouPrimaryButton(
                text = stringResource(R.string.recording_video_permission_grant),
                leadingIcon = Icons.Rounded.Videocam,
                onClick = {
                    viewModel.dismissPermissionsSheet()
                    if (uiState.captureMode == CaptureMode.AUDIO_FALLBACK) {
                        micOnlyPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        val perms = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                            arrayOf(
                                Manifest.permission.CAMERA,
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            )
                        } else {
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                        }
                        mediaPermissionsLauncher.launch(perms)
                    }
                }
            )
            if (uiState.isCameraDeniedPermanently || uiState.isMicDeniedPermanently) {
                FutureYouSecondaryButton(
                    text = stringResource(R.string.recording_video_permission_settings),
                    leadingIcon = Icons.Rounded.Settings,
                    onClick = {
                        viewModel.dismissPermissionsSheet()
                        openAppSettings()
                    }
                )
            }
            if (uiState.captureMode == CaptureMode.VIDEO) {
                FutureYouSecondaryButton(
                    text = "Switch to audio-only",
                    leadingIcon = Icons.Rounded.Mic,
                    onClick = {
                        viewModel.dismissPermissionsSheet()
                        viewModel.setCaptureMode(CaptureMode.AUDIO_FALLBACK)
                    }
                )
            }
        }
    }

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
                .padding(
                    horizontal = AppSpacing.screenHorizontal,
                    vertical = if (isLandscape) AppSpacing.xs else AppSpacing.sm
                ),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) AppSpacing.xs else AppSpacing.smPlus),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            RecordingTopBar(
                uiState = uiState,
                onSelectCategory = { viewModel.selectCategory(it) },
                onNextPrompt = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.nextPrompt()
                },
                onToggleLens = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.toggleLens()
                },
                onSelectQuality = { quality ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectQuality(quality)
                },
                onClose = attemptClose
            )

            // Main stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = uiState.stage,
                    transitionSpec = {
                        fadeIn(MotionTokens.stateTween(220)) togetherWith fadeOut(MotionTokens.stateTween(160))
                    },
                    label = "recording_stage_content",
                    modifier = Modifier.fillMaxSize()
                ) { stage ->
                    when (stage) {
                        ReflectionCaptureStage.READY,
                        ReflectionCaptureStage.RECORDING,
                        ReflectionCaptureStage.PAUSED -> {
                            if (uiState.captureMode == CaptureMode.VIDEO) {
                                VideoCaptureStage(
                                    uiState = uiState,
                                    hasCameraPermission = hasCameraPermission,
                                    hasMicPermission = hasMicPermission,
                                    viewModel = viewModel,
                                    animationsEnabled = animationsEnabled,
                                    isLandscape = isLandscape,
                                    onRequestPermissions = { viewModel.showPermissionsSheet() },
                                    onOpenSettings = openAppSettings,
                                    onSwitchToAudio = { viewModel.setCaptureMode(CaptureMode.AUDIO_FALLBACK) }
                                )
                            } else {
                                AudioFallbackStage(
                                    uiState = uiState,
                                    hasMicPermission = hasMicPermission,
                                    animationsEnabled = animationsEnabled,
                                    isLandscape = isLandscape,
                                    onRequestMic = { viewModel.showPermissionsSheet() },
                                    onOpenSettings = openAppSettings,
                                    onSwitchToVideo = { viewModel.setCaptureMode(CaptureMode.VIDEO) }
                                )
                            }
                        }

                        ReflectionCaptureStage.FINALIZING,
                        ReflectionCaptureStage.VALIDATING,
                        ReflectionCaptureStage.SAVING -> {
                            ProcessingStageCard(uiState = uiState)
                        }

                        ReflectionCaptureStage.PREVIEW -> {
                            PreviewReviewStage(
                                uiState = uiState,
                                isLandscape = isLandscape,
                                onPlaybackError = { viewModel.onPreviewPlaybackError(it) }
                            )
                        }

                        ReflectionCaptureStage.ERROR -> {
                            ErrorRecoveryStage(
                                uiState = uiState,
                                onRetry = { viewModel.dismissError() },
                                onRetrySave = { viewModel.saveAndSubmit(onComplete) },
                                onSwitchToAudio = { viewModel.setCaptureMode(CaptureMode.AUDIO_FALLBACK) },
                                onOpenSettings = openAppSettings
                            )
                        }
                    }
                }
            }

            // Bottom action controls
            RecordingControlsBar(
                uiState = uiState,
                hasCameraPermission = hasCameraPermission,
                hasMicPermission = hasMicPermission,
                onStartCapture = {
                    if (uiState.captureMode == CaptureMode.VIDEO) {
                        if (hasCameraPermission && hasMicPermission) {
                            if (viewModel.startVideoCapture(includeAudio = true)) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        } else {
                            viewModel.showPermissionsSheet()
                        }
                    } else {
                        if (hasMicPermission) {
                            if (viewModel.startCapture()) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        } else {
                            viewModel.showPermissionsSheet()
                        }
                    }
                },
                onPause = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.pauseCapture()
                },
                onResume = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.resumeCapture()
                },
                onStop = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.stopCapture()
                },
                onRetake = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.retake()
                },
                onDiscard = {
                    viewModel.requestDiscard()
                },
                onSave = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.saveAndSubmit(onComplete)
                },
                onSwitchToAudio = {
                    viewModel.setCaptureMode(CaptureMode.AUDIO_FALLBACK)
                },
                onImportVideo = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                }
            )
        }
    }
}

@Composable
private fun RecordingTopBar(
    uiState: RecordingUiState,
    onSelectCategory: (String) -> Unit,
    onNextPrompt: () -> Unit,
    onToggleLens: () -> Unit,
    onSelectQuality: (VideoCaptureQuality) -> Unit,
    onClose: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val isReady = uiState.stage == ReflectionCaptureStage.READY
    val showCameraControls = isReady && uiState.captureMode == CaptureMode.VIDEO && !uiState.cameraUnavailableDetected

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                modifier = Modifier.weight(1f)
            ) {
                StatusChip(
                    label = uiState.promptCategory,
                    containerColor = palette.brandPrimarySoft,
                    contentColor = MaterialTheme.colorScheme.primary
                )
                if (uiState.captureMode == CaptureMode.AUDIO_FALLBACK) {
                    StatusChip(
                        label = "Audio only",
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = palette.mutedText
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                if (showCameraControls) {
                    val supportedQualities = uiState.capabilities.supportedQualities
                        .ifEmpty { listOf(VideoCaptureQuality.HD_720P) }
                    val nextQuality = if (supportedQualities.size > 1) {
                        if (uiState.quality == VideoCaptureQuality.HD_720P) {
                            VideoCaptureQuality.FHD_1080P
                        } else {
                            VideoCaptureQuality.HD_720P
                        }
                    } else null

                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .defaultMinSize(minWidth = AppSpacing.minTouchTarget, minHeight = AppSpacing.minTouchTarget)
                            .clip(AppShapes.Pill)
                            .semantics {
                                contentDescription = "Video quality ${uiState.quality.label}"
                                stateDescription = if (nextQuality != null) "Tap to switch to ${nextQuality.label}" else uiState.quality.resolutionLabel
                                role = Role.Button
                            }
                            .let { mod ->
                                if (nextQuality != null) {
                                    mod.clickable { onSelectQuality(nextQuality) }
                                } else {
                                    mod
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = uiState.quality.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (uiState.capabilities.hasFrontCamera && uiState.capabilities.hasBackCamera) {
                        FutureYouIconButton(
                            icon = Icons.Rounded.Cameraswitch,
                            contentDescription = if (uiState.lens == CameraLensOption.FRONT) {
                                "Switch to back camera"
                            } else {
                                "Switch to front camera"
                            },
                            onClick = onToggleLens,
                            size = AppSpacing.minTouchTarget
                        )
                    }
                }

                if (isReady) {
                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                            .clip(AppShapes.Pill)
                            .clickable(onClick = onNextPrompt)
                            .semantics {
                                contentDescription = "Next prompt"
                                role = Role.Button
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Prompt",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                FutureYouIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close recording screen",
                    onClick = onClose,
                    size = AppSpacing.minTouchTarget
                )
            }
        }

        if (isReady && uiState.availableCategories.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                uiState.availableCategories.forEach { category ->
                    val selected = category.equals(uiState.selectedCategoryFilter, ignoreCase = true)
                    Surface(
                        shape = AppShapes.Pill,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(AppShapes.Pill)
                            .clickable { onSelectCategory(category) }
                            .semantics {
                                contentDescription = "$category prompts"
                                stateDescription = if (selected) "Selected" else "Not selected"
                                role = Role.Tab
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else palette.mutedText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCaptureStage(
    uiState: RecordingUiState,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    viewModel: RecordingViewModel,
    animationsEnabled: Boolean,
    isLandscape: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchToAudio: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val hasBothPermissions = hasCameraPermission && hasMicPermission
    val isActiveCapture = uiState.stage == ReflectionCaptureStage.RECORDING ||
        uiState.stage == ReflectionCaptureStage.PAUSED

    if (!hasBothPermissions && !isActiveCapture) {
        PermissionRecoveryCard(
            uiState = uiState,
            hasCameraPermission = hasCameraPermission,
            hasMicPermission = hasMicPermission,
            onRequestPermissions = onRequestPermissions,
            onOpenSettings = onOpenSettings,
            onSwitchToAudio = onSwitchToAudio
        )
        return
    }

    if (uiState.cameraUnavailableDetected && !isActiveCapture) {
        NoCameraFallbackCard(
            prompt = uiState.prompt,
            onSwitchToAudio = onSwitchToAudio
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(AppShapes.CardHero)
            .background(VideoStageBackdrop)
            .border(
                width = if (uiState.stage == ReflectionCaptureStage.RECORDING) 2.dp else 1.dp,
                color = when (uiState.stage) {
                    ReflectionCaptureStage.RECORDING -> palette.brandPrimary
                    ReflectionCaptureStage.PAUSED -> palette.warning
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                shape = AppShapes.CardHero
            )
    ) {
        // Keep stopActiveCaptureOnDispose = false so rotation never terminates or deletes an active recording.
        ReflectionCameraPreview(
            controller = viewModel.videoController,
            lens = uiState.lens,
            quality = uiState.quality,
            stopActiveCaptureOnDispose = false,
            onCapabilitiesChanged = { viewModel.onCapabilitiesChanged(it) },
            onCameraError = { viewModel.onCameraError(it) },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle dark scrims for guaranteed WCAG legibility over live video feed
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x990A100E), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xBB0A100E))
                    )
                )
        )

        // Soft framing guide only before recording starts
        if (uiState.stage == ReflectionCaptureStage.READY && !isLandscape) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 42.dp, vertical = 92.dp)
            ) {
                val guideStroke = Stroke(width = 1.5.dp.toPx())
                val ovalW = size.width * 0.72f
                val ovalH = size.height * 0.62f
                drawOval(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset((size.width - ovalW) / 2f, size.height * 0.14f),
                    size = Size(ovalW, ovalH),
                    style = guideStroke
                )
            }
        }

        // Compact prompt card anchored at the top so speaker naturally looks near the camera lens
        Surface(
            shape = AppShapes.Card,
            color = VideoOverlayGlass,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = AppSpacing.smPlus, vertical = AppSpacing.smPlus)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.smPlus),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = when (uiState.stage) {
                        ReflectionCaptureStage.READY -> "YOUR PROMPT"
                        ReflectionCaptureStage.RECORDING -> "SPEAKING ON"
                        else -> "PAUSED ON"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = VideoOverlayMuted
                )
                AnimatedContent(
                    targetState = uiState.prompt,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "video_prompt_swap"
                ) { prompt ->
                    Text(
                        text = prompt,
                        style = if (isLandscape) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        color = VideoOverlayText,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Low-storage warning (non-blocking between 50 MB and 100 MB)
        if (uiState.stage == ReflectionCaptureStage.READY &&
            uiState.availableStorageBytes in ReflectionCaptureDefaults.MIN_STORAGE_BYTES until ReflectionCaptureDefaults.LOW_STORAGE_WARNING_BYTES
        ) {
            Surface(
                shape = AppShapes.Pill,
                color = palette.warningContainer.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = AppSpacing.md)
            ) {
                Text(
                    text = "Low storage (${RecordingViewModel.formatMegabytes(uiState.availableStorageBytes)} MB free)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.onWarningContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Live telemetry strip during RECORDING / PAUSED
        if (isActiveCapture) {
            LiveRecordingStatusStrip(
                uiState = uiState,
                animationsEnabled = animationsEnabled,
                darkOverlay = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(AppSpacing.smPlus)
                    .fillMaxWidth()
            )
        } else {
            // Subtle calm Saarthi readiness badge in READY
            Surface(
                shape = AppShapes.Pill,
                color = VideoOverlayGlass,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.md)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompanionCharacter(
                        mood = uiState.saarthiMood,
                        size = 28.dp,
                        contentDescription = uiState.saarthiMood.defaultContentDescription()
                    )
                    Text(
                        text = uiState.saarthiMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = VideoOverlayText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveRecordingStatusStrip(
    uiState: RecordingUiState,
    animationsEnabled: Boolean,
    darkOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    val isRecording = uiState.stage == ReflectionCaptureStage.RECORDING
    val approachingLimit = RecordingViewModel.isApproachingSizeLimit(
        uiState.recordedBytes,
        uiState.maxFileSizeBytes
    )

    val dotAlpha by if (animationsEnabled && isRecording) {
        rememberInfiniteTransition(label = "live_rec_dot").animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(950, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rec_dot_alpha"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val containerBg = if (darkOverlay) VideoOverlayGlass else MaterialTheme.colorScheme.surface
    val textColor = if (darkOverlay) VideoOverlayText else MaterialTheme.colorScheme.onSurface
    val mutedColor = if (darkOverlay) VideoOverlayMuted else palette.mutedText
    val borderColor = if (darkOverlay) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant

    val elapsedText = RecordingViewModel.formatDurationMs(uiState.durationMs)
    val maxText = RecordingViewModel.formatDurationMs(uiState.maxDurationMs)
    val sizeText = "${RecordingViewModel.formatMegabytes(uiState.recordedBytes)} / 50 MB"

    Surface(
        shape = AppShapes.Card,
        color = containerBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.smPlus, vertical = AppSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Status dot + Timer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.semantics {
                        contentDescription = "Elapsed recording time $elapsedText of $maxText"
                        stateDescription = if (isRecording) "Recording" else "Paused"
                        liveRegion = LiveRegionMode.Polite
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .alpha(if (isRecording) dotAlpha else 1f)
                            .background(
                                color = if (isRecording) RecordingDotRed else palette.warning,
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = elapsedText,
                        style = NumericTextStyles.HeroTimer.copy(fontSize = 26.sp, lineHeight = 30.sp),
                        color = textColor
                    )
                    Text(
                        text = "/ $maxText",
                        style = NumericTextStyles.Caption,
                        color = mutedColor
                    )
                }

                // Compact Saarthi badge (low-distraction)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompanionCharacter(
                        mood = uiState.saarthiMood,
                        size = 32.dp,
                        audioLevel = uiState.audioAmplitude,
                        contentDescription = uiState.saarthiMood.defaultContentDescription()
                    )
                }
            }

            // Bottom row: real-time mic equalizer + file size badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MicEqualizerBar(
                    samples = uiState.waveformSamples,
                    isRecording = isRecording,
                    darkOverlay = darkOverlay,
                    audioAmplitude = uiState.audioAmplitude
                )

                Surface(
                    shape = AppShapes.Pill,
                    color = if (approachingLimit) {
                        palette.warningContainer.copy(alpha = 0.92f)
                    } else if (darkOverlay) {
                        Color.White.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    }
                ) {
                    Text(
                        text = sizeText,
                        style = NumericTextStyles.Caption.copy(fontWeight = FontWeight.SemiBold),
                        color = if (approachingLimit) palette.onWarningContainer else textColor,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .semantics {
                                contentDescription = "Recorded size $sizeText"
                            }
                    )
                }
            }

            if (!uiState.audioIssueMessage.isNullOrBlank()) {
                Text(
                    text = uiState.audioIssueMessage,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (darkOverlay) Color(0xFFFFB4AB) else palette.destructive,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            if (!uiState.limitReachedNote.isNullOrBlank()) {
                Text(
                    text = uiState.limitReachedNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (darkOverlay) Color(0xFFFFD89B) else palette.warning
                )
            }
        }
    }
}

@Composable
private fun MicEqualizerBar(
    samples: List<Float>,
    isRecording: Boolean,
    darkOverlay: Boolean,
    audioAmplitude: Float,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    val activeColor = when {
        !isRecording -> palette.warning.copy(alpha = 0.7f)
        darkOverlay -> BrandPalette.DarkPrimary
        else -> palette.brandPrimary
    }
    val micLevelPct = (audioAmplitude * 100).toInt().coerceIn(0, 100)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.semantics {
            contentDescription = if (isRecording) {
                "Microphone active, level $micLevelPct percent"
            } else {
                "Microphone paused"
            }
        }
    ) {
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = null,
            tint = activeColor,
            modifier = Modifier.size(16.dp)
        )
        Canvas(
            modifier = Modifier
                .width(120.dp)
                .height(22.dp)
        ) {
            val count = samples.size.coerceAtLeast(1)
            val barW = 3.5.dp.toPx()
            val gap = (size.width - count * barW) / (count - 1).coerceAtLeast(1)
            samples.forEachIndexed { idx, raw ->
                val level = if (isRecording) raw.coerceIn(0f, 1f) else 0f
                val barH = if (level <= 0.01f) {
                    2.dp.toPx()
                } else {
                    (size.height * level).coerceAtLeast(3.dp.toPx())
                }
                drawRoundRect(
                    color = if (level <= 0.01f) activeColor.copy(alpha = 0.35f) else activeColor,
                    topLeft = Offset(idx * (barW + gap), (size.height - barH) / 2f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW, barW)
                )
            }
        }
    }
}

@Composable
private fun AudioFallbackStage(
    uiState: RecordingUiState,
    hasMicPermission: Boolean,
    animationsEnabled: Boolean,
    isLandscape: Boolean,
    onRequestMic: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchToVideo: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    if (!hasMicPermission && uiState.stage == ReflectionCaptureStage.READY) {
        PermissionRecoveryCard(
            uiState = uiState,
            hasCameraPermission = true,
            hasMicPermission = false,
            onRequestPermissions = onRequestMic,
            onOpenSettings = onOpenSettings,
            onSwitchToAudio = {}
        )
        return
    }

    val isRecording = uiState.stage == ReflectionCaptureStage.RECORDING
    val animatedRingScale by animateFloatAsState(
        targetValue = if (isRecording && animationsEnabled) 1f + uiState.audioAmplitude * 0.08f else 1f,
        animationSpec = tween(110),
        label = "audio_ring_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) AppSpacing.sm else AppSpacing.md, Alignment.CenterVertically)
    ) {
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
                    text = if (isRecording) "Speaking on" else "Your prompt",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
                Text(
                    text = uiState.prompt,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }

        CompanionCharacter(
            mood = uiState.saarthiMood,
            size = if (isLandscape) 64.dp else 84.dp,
            audioLevel = uiState.audioAmplitude,
            contentDescription = uiState.saarthiMood.defaultContentDescription()
        )

        Box(
            modifier = Modifier.size(if (isLandscape) 170.dp else 210.dp),
            contentAlignment = Alignment.Center
        ) {
            val primaryColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.outlineVariant
            val ringColor = when (uiState.stage) {
                ReflectionCaptureStage.RECORDING -> primaryColor
                ReflectionCaptureStage.PAUSED -> palette.warning
                else -> primaryColor.copy(alpha = 0.35f)
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val baseR = size.minDimension / 2f - 14.dp.toPx()
                if (isRecording) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.14f + uiState.audioAmplitude * 0.14f),
                        radius = (baseR + 10.dp.toPx()) * animatedRingScale,
                        center = Offset(cx, cy)
                    )
                }
                drawCircle(
                    color = if (palette.isDark) Color(0xFF1A2022) else Color.White,
                    radius = baseR,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = if (uiState.stage == ReflectionCaptureStage.READY) trackColor else ringColor,
                    radius = baseR,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (isRecording) 5.dp.toPx() else 3.dp.toPx())
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                Text(
                    text = RecordingViewModel.formatDurationMs(uiState.durationMs),
                    style = NumericTextStyles.HeroTimer.copy(fontSize = if (isLandscape) 34.sp else 40.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics {
                        contentDescription = "Elapsed audio time ${RecordingViewModel.formatDurationMs(uiState.durationMs)}"
                        liveRegion = LiveRegionMode.Polite
                    }
                )
                Text(
                    text = "${RecordingViewModel.formatMegabytes(uiState.recordedBytes)} / 50 MB",
                    style = NumericTextStyles.Caption,
                    color = palette.mutedText
                )
                MicEqualizerBar(
                    samples = uiState.waveformSamples,
                    isRecording = isRecording,
                    darkOverlay = false,
                    audioAmplitude = uiState.audioAmplitude
                )
            }
        }

        if (uiState.stage == ReflectionCaptureStage.READY && !uiState.cameraUnavailableDetected) {
            TextButton(
                onClick = onSwitchToVideo,
                modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Use video instead", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun PermissionRecoveryCard(
    uiState: RecordingUiState,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchToAudio: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val needsBoth = uiState.captureMode == CaptureMode.VIDEO
    val permanentlyDenied = (needsBoth && uiState.isCameraDeniedPermanently) || uiState.isMicDeniedPermanently

    AnimatedCard(
        shape = AppShapes.CardHero,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            CompanionCharacter(
                mood = CompanionMood.WELCOMING,
                size = 82.dp,
                contentDescription = CompanionMood.WELCOMING.defaultContentDescription()
            )
            Text(
                text = if (needsBoth) {
                    stringResource(R.string.recording_video_permission_title)
                } else {
                    "Microphone access"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (needsBoth) {
                    buildString {
                        append("Allow ")
                        if (!hasCameraPermission && !hasMicPermission) {
                            append("camera and microphone")
                        } else if (!hasCameraPermission) {
                            append("camera")
                        } else {
                            append("microphone")
                        }
                        append(" access to record portrait video reflections with Saarthi.")
                    }
                } else {
                    "Allow microphone access to record your audio reflection privately on this device."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )

            FutureYouPrimaryButton(
                text = if (permanentlyDenied) {
                    stringResource(R.string.recording_video_permission_settings)
                } else {
                    stringResource(R.string.recording_video_permission_grant)
                },
                leadingIcon = if (permanentlyDenied) Icons.Rounded.Settings else Icons.Rounded.Videocam,
                onClick = if (permanentlyDenied) onOpenSettings else onRequestPermissions
            )

            if (!permanentlyDenied && (uiState.isCameraDeniedPermanently || uiState.isMicDeniedPermanently)) {
                FutureYouSecondaryButton(
                    text = stringResource(R.string.recording_video_permission_settings),
                    leadingIcon = Icons.Rounded.Settings,
                    onClick = onOpenSettings
                )
            }

            if (needsBoth) {
                FutureYouSecondaryButton(
                    text = "Switch to audio-only",
                    leadingIcon = Icons.Rounded.Mic,
                    onClick = onSwitchToAudio
                )
            }
        }
    }
}

@Composable
private fun NoCameraFallbackCard(
    prompt: String,
    onSwitchToAudio: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard(
        shape = AppShapes.CardHero,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Icon(
                imageVector = Icons.Rounded.VideocamOff,
                contentDescription = null,
                tint = palette.warning,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = "Camera unavailable",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "No camera hardware was detected on this device. You can record your reflection in audio-only mode for: \"$prompt\"",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )
            FutureYouPrimaryButton(
                text = "Switch to audio-only",
                leadingIcon = Icons.Rounded.Mic,
                onClick = onSwitchToAudio
            )
        }
    }
}

@Composable
private fun ProcessingStageCard(uiState: RecordingUiState) {
    val palette = FutureYouThemeTokens.colors
    val label = when (uiState.stage) {
        ReflectionCaptureStage.FINALIZING -> if (uiState.captureMode == CaptureMode.VIDEO) {
            "Finalizing video…"
        } else {
            "Finalizing audio…"
        }
        ReflectionCaptureStage.VALIDATING -> "Checking audio & video sync…"
        ReflectionCaptureStage.SAVING -> "Saving privately…"
        else -> "Preparing…"
    }

    AnimatedCard(
        shape = AppShapes.CardHero,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.xl)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            CompanionCharacter(
                mood = uiState.saarthiMood,
                size = 86.dp,
                contentDescription = uiState.saarthiMood.defaultContentDescription()
            )
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = when (uiState.stage) {
                    ReflectionCaptureStage.SAVING ->
                        "Saving to private storage first. Gallery export & cloud upload will run independently."
                    ReflectionCaptureStage.VALIDATING ->
                        "Verifying track health, duration, and 50 MB upload cap."
                    else ->
                        "Hold steady for just a moment."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewReviewStage(
    uiState: RecordingUiState,
    isLandscape: Boolean,
    onPlaybackError: (String) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val previewPath = uiState.previewFilePath
    val validation = uiState.validationResult
    val isVideo = uiState.captureMode == CaptureMode.VIDEO && validation?.hasVideoTrack == true

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        // Header strip with Saarthi encouragement
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            CompanionCharacter(
                mood = CompanionMood.ENCOURAGING,
                size = 44.dp,
                contentDescription = CompanionMood.ENCOURAGING.defaultContentDescription()
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.recording_video_review_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = uiState.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Media3 ExoPlayer preview
        if (!previewPath.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { mod ->
                        if (isVideo) {
                            mod.weight(1f)
                        } else {
                            mod.height(if (isLandscape) 100.dp else 132.dp)
                        }
                    }
                    .clip(AppShapes.CardHero)
                    .background(VideoStageBackdrop)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, AppShapes.CardHero)
            ) {
                PlayLocalVideoPlayer(
                    videoPath = previewPath,
                    onPlaybackError = onPlaybackError,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (!isVideo) {
            Spacer(Modifier.height(AppSpacing.xs))
        }

        // Real metadata chips
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            StatusChip(
                label = RecordingViewModel.formatDurationMs(uiState.durationMs),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
            StatusChip(
                label = "${RecordingViewModel.formatMegabytes(validation?.fileSizeBytes ?: uiState.recordedBytes)} MB",
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
            val width = validation?.width
            val height = validation?.height
            if (isVideo && width != null && height != null) {
                StatusChip(
                    label = "${width}×${height}",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }
            val audioStatus = validation?.audioSignalStatus ?: AudioSignalStatus.UNKNOWN
            val audioBadgeColor = when (audioStatus) {
                AudioSignalStatus.USABLE_AUDIO -> palette.successContainer
                AudioSignalStatus.SILENT_OR_NOISE_FLOOR,
                AudioSignalStatus.NO_AUDIO_TRACK,
                AudioSignalStatus.CAPTURE_ERROR -> palette.warningContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            }
            val audioBadgeContent = when (audioStatus) {
                AudioSignalStatus.USABLE_AUDIO -> palette.onSuccessContainer
                AudioSignalStatus.SILENT_OR_NOISE_FLOOR,
                AudioSignalStatus.NO_AUDIO_TRACK,
                AudioSignalStatus.CAPTURE_ERROR -> palette.onWarningContainer
                else -> palette.mutedText
            }
            StatusChip(
                label = when {
                    audioStatus == AudioSignalStatus.SILENT_OR_NOISE_FLOOR -> "Silent / no speech"
                    audioStatus == AudioSignalStatus.LOW_LEVEL -> "Quiet audio"
                    audioStatus == AudioSignalStatus.NO_AUDIO_TRACK -> "No audio track"
                    isVideo && validation?.hasAudioTrack == true -> "Video + Audio"
                    isVideo -> "Video track"
                    else -> "Audio track"
                },
                containerColor = audioBadgeColor,
                contentColor = audioBadgeContent,
                dotColor = if (audioStatus == AudioSignalStatus.USABLE_AUDIO) palette.success else palette.warning
            )
            if (uiState.importSource == ImportSource.IMPORTED_PICKER) {
                StatusChip(
                    label = "Imported",
                    containerColor = palette.brandPrimarySoft,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (!uiState.audioIssueMessage.isNullOrBlank()) {
            Surface(
                shape = AppShapes.OptionRow,
                color = palette.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = uiState.audioIssueMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onWarningContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (isVideo && uiState.importSource == ImportSource.CAPTURED) {
            Text(
                text = "A copy will also be saved to Movies/future-you/",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }

        if (!uiState.errorMessage.isNullOrBlank()) {
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = palette.destructive,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Assertive },
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ErrorRecoveryStage(
    uiState: RecordingUiState,
    onRetry: () -> Unit,
    onRetrySave: () -> Unit,
    onSwitchToAudio: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val hasValidPreviewToSave = !uiState.previewFilePath.isNullOrBlank() &&
        uiState.validationResult?.isValid == true
    val isPermissionOrHardwareError = uiState.errorCode == CameraCaptureErrorCodes.PERMISSION_DENIED ||
        uiState.errorCode == CameraCaptureErrorCodes.CAMERA_ERROR ||
        uiState.errorCode == CameraCaptureErrorCodes.MIC_ERROR ||
        uiState.cameraUnavailableDetected

    AnimatedCard(
        shape = AppShapes.CardHero,
        borderColor = palette.destructive.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.lg)
                .semantics { liveRegion = LiveRegionMode.Assertive },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            CompanionCharacter(
                mood = CompanionMood.ERROR,
                size = 80.dp,
                contentDescription = CompanionMood.ERROR.defaultContentDescription()
            )
            Text(
                text = if (hasValidPreviewToSave) "Couldn't save reflection" else "Let's try that again",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = uiState.errorMessage ?: stringResource(R.string.error_recording_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )
            if (hasValidPreviewToSave) {
                FutureYouPrimaryButton(
                    text = "Retry save",
                    leadingIcon = Icons.Rounded.CheckCircle,
                    onClick = onRetrySave
                )
                FutureYouSecondaryButton(
                    text = "Back to preview",
                    onClick = onRetry
                )
            } else {
                FutureYouPrimaryButton(
                    text = "Try again",
                    leadingIcon = Icons.Rounded.Refresh,
                    onClick = onRetry
                )
                if (uiState.errorCode == CameraCaptureErrorCodes.PERMISSION_DENIED) {
                    FutureYouSecondaryButton(
                        text = stringResource(R.string.recording_video_permission_settings),
                        leadingIcon = Icons.Rounded.Settings,
                        onClick = onOpenSettings
                    )
                }
                if (uiState.captureMode == CaptureMode.VIDEO && isPermissionOrHardwareError) {
                    FutureYouSecondaryButton(
                        text = "Switch to audio-only",
                        leadingIcon = Icons.Rounded.Mic,
                        onClick = onSwitchToAudio
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingControlsBar(
    uiState: RecordingUiState,
    hasCameraPermission: Boolean,
    hasMicPermission: Boolean,
    onStartCapture: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onRetake: () -> Unit,
    onDiscard: () -> Unit,
    onSave: () -> Unit,
    onSwitchToAudio: () -> Unit,
    onImportVideo: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val readyPermissionsGranted = if (uiState.captureMode == CaptureMode.VIDEO) {
        hasCameraPermission && hasMicPermission && !uiState.cameraUnavailableDetected
    } else {
        hasMicPermission
    }

    when (uiState.stage) {
        ReflectionCaptureStage.READY -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                if (readyPermissionsGranted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FutureYouIconButton(
                            icon = Icons.Rounded.UploadFile,
                            contentDescription = "Upload existing video from gallery",
                            onClick = onImportVideo,
                            size = AppSpacing.minTouchTarget
                        )

                        // Big tactile circular Record trigger
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onStartCapture)
                                .semantics {
                                    contentDescription = if (uiState.captureMode == CaptureMode.VIDEO) {
                                        "Start video recording"
                                    } else {
                                        "Start audio recording"
                                    }
                                    role = Role.Button
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .background(palette.destructive, CircleShape)
                                )
                            }
                        }

                        if (uiState.captureMode == CaptureMode.VIDEO) {
                            FutureYouIconButton(
                                icon = Icons.Rounded.Mic,
                                contentDescription = "Switch to audio-only mode",
                                onClick = onSwitchToAudio,
                                size = AppSpacing.minTouchTarget
                            )
                        } else {
                            Spacer(modifier = Modifier.size(AppSpacing.minTouchTarget))
                        }
                    }

                    Text(
                        text = "Max 5:00 · 50 MB limit · Saved privately first",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                        textAlign = TextAlign.Center
                    )
                } else {
                    FutureYouSecondaryButton(
                        text = "Upload existing video",
                        leadingIcon = Icons.Rounded.UploadFile,
                        onClick = onImportVideo
                    )
                }
            }
        }

        ReflectionCaptureStage.RECORDING -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FutureYouSecondaryButton(
                    text = "Pause",
                    leadingIcon = Icons.Rounded.Pause,
                    height = AppSpacing.ctaHeight,
                    onClick = onPause,
                    modifier = Modifier.weight(1f)
                )
                FutureYouPrimaryButton(
                    text = "Stop",
                    leadingIcon = Icons.Rounded.Stop,
                    height = AppSpacing.ctaHeight,
                    onClick = onStop,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ReflectionCaptureStage.PAUSED -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FutureYouIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Discard recording",
                    onClick = onDiscard,
                    contentColor = palette.destructive,
                    borderColor = palette.destructive.copy(alpha = 0.45f),
                    size = AppSpacing.ctaHeight
                )
                FutureYouSecondaryButton(
                    text = "Review",
                    leadingIcon = Icons.Rounded.Stop,
                    height = AppSpacing.ctaHeight,
                    onClick = onStop,
                    modifier = Modifier.weight(1f)
                )
                FutureYouPrimaryButton(
                    text = "Resume",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    height = AppSpacing.ctaHeight,
                    onClick = onResume,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ReflectionCaptureStage.PREVIEW -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                FutureYouPrimaryButton(
                    text = stringResource(R.string.recording_video_save_and_analyze),
                    leadingIcon = Icons.Rounded.CheckCircle,
                    onClick = onSave
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    FutureYouSecondaryButton(
                        text = stringResource(R.string.recording_retake),
                        leadingIcon = Icons.Rounded.Refresh,
                        height = AppSpacing.minTouchTarget,
                        onClick = onRetake,
                        modifier = Modifier.weight(1f)
                    )
                    FutureYouSecondaryButton(
                        text = stringResource(R.string.recording_video_discard_confirm),
                        leadingIcon = Icons.Rounded.DeleteOutline,
                        isDestructive = true,
                        height = AppSpacing.minTouchTarget,
                        onClick = onDiscard,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        ReflectionCaptureStage.SAVING -> {
            FutureYouPrimaryButton(
                text = "Saving…",
                enabled = false,
                onClick = {},
                modifier = Modifier.padding(bottom = AppSpacing.xs)
            )
        }

        ReflectionCaptureStage.FINALIZING,
        ReflectionCaptureStage.VALIDATING,
        ReflectionCaptureStage.ERROR -> {
            Spacer(modifier = Modifier.height(AppSpacing.xs))
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun formatTime(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
