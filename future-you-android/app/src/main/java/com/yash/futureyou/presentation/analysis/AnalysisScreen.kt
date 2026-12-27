package com.yash.futureyou.presentation.analysis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.yash.futureyou.domain.model.PublicExportState
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.ReflectionDisplayState
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.domain.model.toDisplayState
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CircularProgressRing
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.FutureYouTopBar
import com.yash.futureyou.presentation.components.LoadingState
import com.yash.futureyou.presentation.components.MetricCard
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.components.defaultContentDescription
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.play.PlayLocalVideoPlayer
import com.yash.futureyou.presentation.viewmodel.AnalysisViewModel
import com.yash.futureyou.presentation.viewmodel.ParsedReflectionAnalysis
import com.yash.futureyou.presentation.viewmodel.PreviousReflectionComparison
import com.yash.futureyou.presentation.viewmodel.TimelineBucketUi
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val WPM_TARGET_MIN = 120f
private const val WPM_TARGET_MAX = 160f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    @Suppress("UNUSED_PARAMETER") recordingId: String,
    onBack: () -> Unit,
    onTryAgain: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    viewModel: AnalysisViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = FutureYouThemeTokens.colors

    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val parsed by viewModel.parsedAnalysis.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val notFound by viewModel.notFound.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val previousComparable by viewModel.previousComparable.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()

    var showDetailedSignals by remember { mutableStateOf(false) }
    var showTranscript by remember { mutableStateOf(true) }
    var showWordTimestamps by remember { mutableStateOf(false) }
    var transcriptCopied by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var dismissedNotifPrompt by remember { mutableStateOf(false) }
    var failedVideoSources by remember(recording?.id) { mutableStateOf<Set<String>>(emptySet()) }

    var hasNotifPermission by remember(context) {
        mutableStateOf(hasPostNotificationsPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (granted) {
            dismissedNotifPrompt = true
        }
    }

    val dateTimeFormatter = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }
    val shortDateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    if (showDeleteConfirm && recording != null) {
        val target = recording!!
        val hasPublicCopy = target.publicExportState == PublicExportState.EXPORTED.name ||
            !target.publicMediaUri.isNullOrBlank()
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this reflection?") },
            text = {
                Text(
                    buildString {
                        append("This permanently removes the coaching report and the private copy on this device")
                        if (hasPublicCopy) {
                            append(", as well as the exported copy in Movies/future-you/")
                            if (!target.publicExportFileName.isNullOrBlank()) {
                                append(target.publicExportFileName)
                            }
                        }
                        append(". This action cannot be undone.")
                    }
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    onClick = {
                        val id = target.id
                        showDeleteConfirm = false
                        viewModel.deleteRecording(id) { onBack() }
                    }
                ) {
                    Text("Delete", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    onClick = { showDeleteConfirm = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            FutureYouTopBar(
                title = "Coaching report",
                onBack = onBack,
                modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal),
                trailing = {
                    if (recording != null) {
                        FutureYouIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete reflection",
                            onClick = { showDeleteConfirm = true },
                            size = 48.dp
                        )
                    }
                }
            )

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingState(
                            label = "Loading reflection",
                            subtitle = "Reading saved details from this device."
                        )
                    }
                }
                notFound || recording == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(AppSpacing.screenHorizontal),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedCard(shape = AppShapes.CardHero) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(AppSpacing.lg),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                            ) {
                                CompanionCharacter(
                                    mood = CompanionMood.EMPATHETIC,
                                    size = 92.dp,
                                    contentDescription = CompanionMood.EMPATHETIC.defaultContentDescription()
                                )
                                Text(
                                    text = "Reflection not found",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "This reflection may have been deleted or belongs to a different account on this device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.mutedText,
                                    textAlign = TextAlign.Center
                                )
                                FutureYouPrimaryButton(
                                    text = "Back",
                                    onClick = onBack
                                )
                            }
                        }
                    }
                }
                else -> {
                    val rec = recording!!
                    val displayState = rec.toDisplayState()
                    val isResultsReady = rec.syncStatus == SyncStatus.COMPLETED
                    val showScoreRing = isResultsReady && rec.overallScore != null
                    val versionLabel = parsed.analysisVersion ?: rec.analysisVersion
                    val actionableFeedback = rec.feedback.trim().takeIf {
                        it.isNotEmpty() && !it.startsWith("Captured audio locally", ignoreCase = true)
                    }

                    val showContextualNotifPrompt = !dismissedNotifPrompt &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !hasNotifPermission &&
                        displayState in setOf(
                            ReflectionDisplayState.UPLOADING,
                            ReflectionDisplayState.UPLOAD_COMPLETED,
                            ReflectionDisplayState.QUEUED,
                            ReflectionDisplayState.ANALYZING
                        )

                    val resolvedVideoSource = remember(rec.id, rec.isVideo, rec.localMediaPath, rec.publicMediaUri, parsed.playbackUrl, failedVideoSources) {
                        if (!rec.isVideo) {
                            VideoPlaybackSource.None
                        } else {
                            val localFile = File(rec.localMediaPath)
                            val localAvailable = localFile.exists() && localFile.canRead() && localFile.length() > 0L
                            when {
                                localAvailable && "local" !in failedVideoSources ->
                                    VideoPlaybackSource.LocalFile(localFile.absolutePath)
                                !rec.publicMediaUri.isNullOrBlank() && "public" !in failedVideoSources ->
                                    VideoPlaybackSource.ContentOrRemoteUri(rec.publicMediaUri, "public")
                                !parsed.playbackUrl.isNullOrBlank() && "remote" !in failedVideoSources ->
                                    VideoPlaybackSource.ContentOrRemoteUri(parsed.playbackUrl!!, "remote")
                                else ->
                                    VideoPlaybackSource.Unavailable
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = AppSpacing.screenHorizontal,
                            end = AppSpacing.screenHorizontal,
                            top = AppSpacing.sm,
                            bottom = AppSpacing.xl
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        // Status Banner (all 10 truthful states)
                        item(key = "status_banner") {
                            ReflectionStatusBannerCard(
                                recording = rec,
                                displayState = displayState,
                                sessionExpired = sessionState.sessionExpired,
                                isSyncing = isSyncing,
                                onRetrySync = { viewModel.retrySync(rec.id) },
                                onRefreshStatus = { viewModel.refreshStatus(rec.id) },
                                onOpenProfile = onOpenProfile,
                                onRecordAgain = onTryAgain
                            )
                        }

                        // Contextual Notification Opt-In (API 33+)
                        if (showContextualNotifPrompt) {
                            item(key = "notif_opt_in") {
                                AnimatedCard(containerColor = palette.selectedCardFill) {
                                    Column(
                                        modifier = Modifier.padding(AppSpacing.cardPadding),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.NotificationsActive,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Get notified when your report is ready",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = "You can close the app while we analyze your reflection. Allow notifications for a gentle ping when feedback arrives.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.mutedText
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                        ) {
                                            FutureYouPrimaryButton(
                                                text = "Allow",
                                                height = 48.dp,
                                                onClick = {
                                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            FutureYouSecondaryButton(
                                                text = "Not now",
                                                height = 48.dp,
                                                onClick = { dismissedNotifPrompt = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Public Gallery Export Status (video reflections)
                        if (rec.isVideo) {
                            item(key = "gallery_export") {
                                GalleryExportCard(
                                    recording = rec,
                                    isExporting = isExporting,
                                    exportMessage = exportMessage,
                                    onRetryExport = { viewModel.retryExport(rec.id) }
                                )
                            }
                        }

                        // Section A — Performance Overview
                        item(key = "section_overview") {
                            AnimatedCard(shape = AppShapes.CardHero) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(AppSpacing.lg),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                ) {
                                    Text(
                                        text = "Performance overview",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .align(Alignment.Start)
                                            .semantics { heading() }
                                    )

                                    if (showScoreRing) {
                                        val score = rec.overallScore!!
                                        CircularProgressRing(
                                            progress = score / 100f,
                                            size = 152.dp,
                                            strokeWidth = 13.dp,
                                            progressColor = when {
                                                score >= 75 -> palette.success
                                                score >= 50 -> palette.warning
                                                else -> palette.destructive
                                            }
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = score.toString(),
                                                    style = NumericTextStyles.HeroScore,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "overall score",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.mutedText
                                                )
                                            }
                                        }
                                    } else if (isResultsReady && parsed.isAudioNonUsable) {
                                        Surface(
                                            shape = AppShapes.OptionRow,
                                            color = palette.warningContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(AppSpacing.md),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Score withheld — no usable audio",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = palette.onWarningContainer
                                                )
                                                Text(
                                                    text = "We only detected silence or mic noise floor (${parsed.rmsDbfs?.let { "${formatOneDecimal(it)} dBFS" } ?: parsed.audioSignalQuality}). Record again with a working mic to receive a complete coaching score.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.onWarningContainer
                                                )
                                            }
                                        }
                                    }

                                    // Evidence coverage badge + contributing pillars (v4.0)
                                    val coverage = parsed.evidenceCoverage
                                    if (isResultsReady && coverage != null) {
                                        val coverageLabel = buildString {
                                            append("Evidence: ")
                                            append(coverage.level?.replaceFirstChar { it.uppercase() } ?: "Partial")
                                            if (coverage.availablePillars != null && coverage.totalPillars != null) {
                                                append(" (${coverage.availablePillars}/${coverage.totalPillars} pillars)")
                                            }
                                        }
                                        StatusChip(
                                            label = coverageLabel,
                                            containerColor = when (coverage.level?.lowercase()) {
                                                "full", "high" -> palette.successContainer
                                                "limited", "low", "insufficient" -> palette.warningContainer
                                                else -> palette.infoContainer
                                            },
                                            contentColor = when (coverage.level?.lowercase()) {
                                                "full", "high" -> palette.onSuccessContainer
                                                "limited", "low", "insufficient" -> palette.onWarningContainer
                                                else -> palette.onInfoContainer
                                            }
                                        )
                                        if (!coverage.summary.isNullOrBlank()) {
                                            Text(
                                                text = coverage.summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.mutedText,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }

                                    if (isResultsReady && parsed.pillarContributions.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            parsed.pillarContributions.forEach { pc ->
                                                SignalRow(
                                                    label = pc.label,
                                                    value = if (pc.included && pc.score != null) {
                                                        val pct = pc.normalizedWeight?.let { " (${(it * 100f).toInt()}%)" } ?: ""
                                                        "${pc.score.toInt()}/100$pct"
                                                    } else {
                                                        "Excluded" + (pc.reason?.let { " — $it" } ?: "")
                                                    },
                                                    muted = !pc.included
                                                )
                                            }
                                        }
                                    }

                                    // Metadata chips
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                    ) {
                                        StatusChip(
                                            label = dateTimeFormatter.format(rec.createdAt),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            contentColor = palette.mutedText
                                        )
                                        StatusChip(
                                            label = formatMmSs(rec.durationSeconds),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            contentColor = palette.mutedText
                                        )
                                        if (rec.fileSizeBytes > 0L) {
                                            StatusChip(
                                                label = formatFileSize(rec.fileSizeBytes),
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                contentColor = palette.mutedText
                                            )
                                        }
                                        if (rec.isVideo && rec.videoWidth != null && rec.videoHeight != null) {
                                            StatusChip(
                                                label = "${rec.videoWidth}×${rec.videoHeight}",
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                contentColor = palette.mutedText
                                            )
                                        }
                                        StatusChip(
                                            label = if (rec.isVideo) "Video" else "Audio",
                                            containerColor = palette.brandPrimarySoft,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                        if (!versionLabel.isNullOrBlank()) {
                                            val normalizedVersion = if (versionLabel.startsWith("v", ignoreCase = true)) {
                                                versionLabel
                                            } else {
                                                "v$versionLabel"
                                            }
                                            StatusChip(
                                                label = normalizedVersion,
                                                containerColor = palette.infoContainer,
                                                contentColor = palette.onInfoContainer
                                            )
                                        }
                                    }

                                    if (isResultsReady && (rec.strengths.isNotEmpty() || rec.improvements.isNotEmpty())) {
                                        HorizontalDivider(color = palette.subtleDivider)
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                        ) {
                                            rec.strengths.firstOrNull()?.let { topStrength ->
                                                TakeawayRow(
                                                    icon = Icons.Rounded.CheckCircle,
                                                    tint = palette.success,
                                                    label = "Top strength",
                                                    body = topStrength
                                                )
                                            }
                                            rec.improvements.firstOrNull()?.let { primaryFocus ->
                                                TakeawayRow(
                                                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                                    tint = palette.info,
                                                    label = "Primary focus",
                                                    body = primaryFocus
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Prompt card
                        item(key = "prompt_card") {
                            AnimatedCard {
                                Column(
                                    modifier = Modifier.padding(AppSpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Prompt · ${rec.promptCategory.replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.mutedText
                                    )
                                    Text(
                                        text = rec.prompt,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Section B — Measurements (when completed)
                        if (isResultsReady) {
                            item(key = "section_measurements") {
                                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
                                    Text(
                                        text = "Measurements",
                                        style = MaterialTheme.typography.headlineSmall,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                        MetricCard(
                                            label = "Clarity",
                                            value = rec.clarityScore?.toString() ?: "—",
                                            subtitle = if (rec.clarityScore == null) "Not measured" else "Score / 100",
                                            progress = rec.clarityScore?.div(100f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        MetricCard(
                                            label = "Pacing",
                                            value = rec.pacingScore?.toString() ?: "—",
                                            subtitle = if (rec.pacingScore == null) {
                                                "Not measured"
                                            } else if (rec.wordsPerMinute > 0f) {
                                                "${rec.wordsPerMinute.toInt()} WPM"
                                            } else {
                                                "Target 120–160 WPM"
                                            },
                                            progress = rec.pacingScore?.div(100f),
                                            accentColor = palette.info,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                        MetricCard(
                                            label = "Visual presence",
                                            value = rec.confidenceScore?.toString() ?: "—",
                                            subtitle = if (rec.confidenceScore == null) {
                                                "Not measured"
                                            } else {
                                                "Posture & framing"
                                            },
                                            progress = rec.confidenceScore?.div(100f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        MetricCard(
                                            label = "Tone",
                                            value = rec.toneScore?.toString() ?: "—",
                                            subtitle = if (rec.toneScore == null) {
                                                "Not measured"
                                            } else {
                                                "Text sentiment"
                                            },
                                            progress = rec.toneScore?.div(100f),
                                            accentColor = palette.info,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                        MetricCard(
                                            label = "Energy",
                                            value = rec.energyScore?.toString() ?: "—",
                                            subtitle = if (rec.energyScore == null) {
                                                "Not measured"
                                            } else {
                                                "dBFS / mic-gain"
                                            },
                                            progress = rec.energyScore?.div(100f),
                                            accentColor = palette.warning,
                                            modifier = Modifier.weight(1f)
                                        )
                                        MetricCard(
                                            label = "Structure",
                                            value = rec.structureScore?.toString() ?: "—",
                                            subtitle = if (rec.structureScore == null) "Not measured" else "Score / 100",
                                            progress = rec.structureScore?.div(100f),
                                            accentColor = palette.info,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            // Delivery Stats (WPM, Fillers + /min, Stutter count)
                            item(key = "delivery_stats") {
                                AnimatedCard {
                                    Column(
                                        modifier = Modifier.padding(AppSpacing.cardPadding),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Speed,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text("Delivery stats", style = MaterialTheme.typography.titleLarge)
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Speaking speed", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                                Text(
                                                    text = if (rec.wordsPerMinute > 0f) "${rec.wordsPerMinute.toInt()} WPM" else "—",
                                                    style = NumericTextStyles.StatMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text("Target: 120–160 WPM", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text("Filler words", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                                Text(
                                                    text = if (parsed.isAudioNonUsable) "—" else rec.fillerWordsCount.toString(),
                                                    style = NumericTextStyles.StatMedium,
                                                    color = if (!parsed.isAudioNonUsable && rec.fillerWordsCount > 5) palette.warning else palette.success
                                                )
                                                Text(
                                                    text = if (parsed.isAudioNonUsable) {
                                                        "no speech"
                                                    } else {
                                                        parsed.fillerPerMinute?.let {
                                                            "${formatOneDecimal(it)} / min"
                                                        } ?: "detected"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.mutedText
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                Text("Stutters", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                                                Text(
                                                    text = if (parsed.isAudioNonUsable) "—" else rec.stutterCount.toString(),
                                                    style = NumericTextStyles.StatMedium,
                                                    color = if (!parsed.isAudioNonUsable && rec.stutterCount > 3) palette.warning else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (parsed.isAudioNonUsable) "no speech" else "repetitions",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.mutedText
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Expandable Detailed Acoustic, Visual & Language Signals
                            if (
                                parsed.hasAnyAcousticMetric ||
                                parsed.hasAnyPauseMetric ||
                                parsed.hasAnyVisualMetric ||
                                parsed.hasAnyLanguageMetric ||
                                parsed.unavailableReasons.isNotEmpty()
                            ) {
                                item(key = "detailed_signals") {
                                    DetailedSignalsCard(
                                        parsed = parsed,
                                        expanded = showDetailedSignals,
                                        onToggle = { showDetailedSignals = !showDetailedSignals }
                                    )
                                }
                            }

                            // Honest disclaimers / notes
                            if (
                                parsed.observationNote != null ||
                                parsed.analysisNotes.isNotEmpty() ||
                                rec.unavailableMetrics.isNotEmpty()
                            ) {
                                item(key = "honest_notes") {
                                    AnimatedCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                        Column(
                                            modifier = Modifier.padding(AppSpacing.cardPadding),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Info,
                                                    contentDescription = null,
                                                    tint = palette.mutedText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Measurement notes",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.mutedText
                                                )
                                            }
                                            if (parsed.analysisNotes.isNotEmpty()) {
                                                parsed.analysisNotes.forEach { note ->
                                                    Text(
                                                        text = "• $note",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.mutedText
                                                    )
                                                }
                                            } else if (parsed.observationNote != null) {
                                                Text(
                                                    text = "• ${parsed.observationNote}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.mutedText
                                                )
                                            }
                                            if (rec.unavailableMetrics.isNotEmpty()) {
                                                val suffix = if (!rec.isVideo) " (video capture required for posture metrics)" else ""
                                                Text(
                                                    text = "Not measured on this reflection: ${rec.unavailableMetrics.joinToString(", ")}$suffix.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.mutedText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Section C — Video & Speech Timeline
                        item(key = "section_media_heading") {
                            Text(
                                text = "Video & speech timeline",
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.semantics { heading() }
                            )
                        }

                        item(key = "media_playback") {
                            AnimatedCard {
                                Column(
                                    modifier = Modifier.padding(AppSpacing.cardPadding),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                ) {
                                    Text("Your recording", style = MaterialTheme.typography.titleMedium)
                                    when (resolvedVideoSource) {
                                        is VideoPlaybackSource.LocalFile -> {
                                            PlayLocalVideoPlayer(
                                                videoPath = resolvedVideoSource.path,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(260.dp)
                                                    .clip(AppShapes.OptionRow),
                                                onPlaybackError = {
                                                    failedVideoSources = failedVideoSources + "local"
                                                }
                                            )
                                        }
                                        is VideoPlaybackSource.ContentOrRemoteUri -> {
                                            ReflectionUriVideoPlayer(
                                                uriString = resolvedVideoSource.uri,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(260.dp)
                                                    .clip(AppShapes.OptionRow),
                                                onPlaybackError = {
                                                    failedVideoSources = failedVideoSources + resolvedVideoSource.sourceKey
                                                }
                                            )
                                        }
                                        VideoPlaybackSource.Unavailable -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.surfaceContainerLow, AppShapes.OptionRow)
                                                    .padding(AppSpacing.md),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.VideocamOff,
                                                    contentDescription = null,
                                                    tint = palette.mutedText,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Text(
                                                    text = "Video copy is no longer stored locally.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.mutedText
                                                )
                                            }
                                        }
                                        VideoPlaybackSource.None -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.surfaceContainerLow, AppShapes.OptionRow)
                                                    .padding(AppSpacing.md),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Mic,
                                                    contentDescription = null,
                                                    tint = palette.mutedText,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Text(
                                                    text = "Audio-only reflection (${formatMmSs(rec.durationSeconds)}). Visual posture metrics require video capture.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.mutedText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // WPM Timeline Chart (ONLY when >= 1 reliable bucket)
                        if (isResultsReady && parsed.reliableWpmBuckets.isNotEmpty()) {
                            item(key = "wpm_timeline") {
                                WpmTimelineChartCard(buckets = parsed.reliableWpmBuckets)
                            }
                        }

                        // Pause summary
                        if (isResultsReady && parsed.hasAnyPauseMetric) {
                            item(key = "pause_summary") {
                                AnimatedCard {
                                    Column(
                                        modifier = Modifier.padding(AppSpacing.cardPadding),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                    ) {
                                        Text("Pause summary", style = MaterialTheme.typography.titleMedium)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                        ) {
                                            parsed.pauseCount?.let {
                                                StatusChip(
                                                    label = "Count: $it",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.pauseRatioPercent?.let {
                                                StatusChip(
                                                    label = "Ratio: ${formatOneDecimal(it)}%",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.avgPauseDurationSec?.let {
                                                StatusChip(
                                                    label = "Avg: ${formatOneDecimal(it)} s",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.maxPauseDurationSec?.let {
                                                StatusChip(
                                                    label = "Max: ${formatOneDecimal(it)} s",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Visual observation chips
                        if (isResultsReady && parsed.hasAnyVisualMetric) {
                            item(key = "visual_observations") {
                                AnimatedCard {
                                    Column(
                                        modifier = Modifier.padding(AppSpacing.cardPadding),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                    ) {
                                        Text("Visual observations", style = MaterialTheme.typography.titleMedium)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                        ) {
                                            parsed.bodyVisibilityPercent?.let {
                                                StatusChip(
                                                    label = "Body visible: ${formatOneDecimal(it)}%",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.faceVisibilityPercent?.let {
                                                StatusChip(
                                                    label = "Face visible: ${formatOneDecimal(it)}%",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.headPosition?.let {
                                                StatusChip(
                                                    label = "Head: $it",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.framingScore?.let {
                                                StatusChip(
                                                    label = "Framing: ${it.toInt()}/100",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            parsed.lightingWarning?.let {
                                                StatusChip(
                                                    label = "Lighting: $it",
                                                    containerColor = palette.warningContainer,
                                                    contentColor = palette.onWarningContainer
                                                )
                                            }
                                            if (parsed.occlusionWarning == true) {
                                                StatusChip(
                                                    label = "Possible occlusion detected",
                                                    containerColor = palette.warningContainer,
                                                    contentColor = palette.onWarningContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Collapsible Transcript + Copy + Word timestamps
                        if (rec.transcript.isNotBlank()) {
                            item(key = "transcript_card") {
                                AnimatedCard {
                                    Column(modifier = Modifier.padding(AppSpacing.cardPadding)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clickable { showTranscript = !showTranscript },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Transcript", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                            FutureYouIconButton(
                                                icon = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy transcript",
                                                size = 48.dp,
                                                onClick = {
                                                    clipboard.setText(AnnotatedString(rec.transcript))
                                                    transcriptCopied = true
                                                }
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = if (showTranscript) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = if (showTranscript) "Collapse transcript" else "Expand transcript",
                                                tint = palette.mutedText
                                            )
                                        }
                                        if (transcriptCopied) {
                                            Text(
                                                text = "Copied transcript to clipboard.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.success
                                            )
                                        }
                                        AnimatedVisibility(visible = showTranscript) {
                                            Column(
                                                modifier = Modifier.padding(top = AppSpacing.smPlus),
                                                verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                            ) {
                                                Text(
                                                    text = rec.transcript,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (parsed.wordTimestamps.isNotEmpty()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .defaultMinSize(minHeight = 48.dp)
                                                            .clickable { showWordTimestamps = !showWordTimestamps },
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = "Word timestamps (${parsed.wordTimestamps.size})",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Icon(
                                                            imageVector = if (showWordTimestamps) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                            contentDescription = if (showWordTimestamps) "Hide timestamps" else "Show timestamps",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    AnimatedVisibility(visible = showWordTimestamps) {
                                                        FlowRow(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            parsed.wordTimestamps.take(120).forEach { wt ->
                                                                StatusChip(
                                                                    label = "${wt.word} · ${formatOneDecimal(wt.startSec)}s",
                                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                                    contentColor = MaterialTheme.colorScheme.onSurface
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Section D — Personal Coaching
                        if (isResultsReady && (rec.strengths.isNotEmpty() || rec.improvements.isNotEmpty() || actionableFeedback != null || previousComparable != null)) {
                            item(key = "section_coaching_heading") {
                                Text(
                                    text = "Personal coaching",
                                    style = MaterialTheme.typography.headlineSmall,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }

                            if (rec.strengths.isNotEmpty() || rec.improvements.isNotEmpty() || actionableFeedback != null) {
                                item(key = "coaching_takeaways") {
                                    AnimatedCard {
                                        Column(
                                            modifier = Modifier.padding(AppSpacing.cardPadding),
                                            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                                        ) {
                                            Text("Saarthi's takeaways", style = MaterialTheme.typography.titleLarge)
                                            actionableFeedback?.let { fb ->
                                                Text(
                                                    text = fb,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            rec.strengths.forEach { s ->
                                                TakeawayRow(
                                                    icon = Icons.Rounded.CheckCircle,
                                                    tint = palette.success,
                                                    label = "Strength",
                                                    body = s
                                                )
                                            }
                                            rec.improvements.forEach { imp ->
                                                TakeawayRow(
                                                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                                    tint = palette.info,
                                                    label = "Next focus",
                                                    body = imp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            previousComparable?.let { comparison ->
                                item(key = "comparison_card") {
                                    PreviousComparisonCard(
                                        comparison = comparison,
                                        previousDateLabel = shortDateFormatter.format(Date(comparison.previousDateMs))
                                    )
                                }
                            }
                        }

                        // Bottom Actions
                        item(key = "bottom_actions") {
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                FutureYouPrimaryButton(
                                    text = "Share analysis",
                                    leadingIcon = Icons.Rounded.Share,
                                    onClick = {
                                        val shareText = buildShareSummary(rec, parsed, isResultsReady)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Reflection Summary"))
                                    }
                                )
                                FutureYouSecondaryButton(
                                    text = "Practice again",
                                    leadingIcon = Icons.Rounded.Mic,
                                    onClick = onTryAgain
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed class VideoPlaybackSource {
    data object None : VideoPlaybackSource()
    data class LocalFile(val path: String) : VideoPlaybackSource()
    data class ContentOrRemoteUri(val uri: String, val sourceKey: String) : VideoPlaybackSource()
    data object Unavailable : VideoPlaybackSource()
}

@Composable
private fun ReflectionStatusBannerCard(
    recording: Recording,
    displayState: ReflectionDisplayState,
    sessionExpired: Boolean,
    isSyncing: Boolean,
    onRetrySync: () -> Unit,
    onRefreshStatus: () -> Unit,
    onOpenProfile: () -> Unit,
    onRecordAgain: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors

    val mood = when (displayState) {
        ReflectionDisplayState.SAVED_LOCAL -> CompanionMood.ENCOURAGING
        ReflectionDisplayState.WAITING_FOR_INTERNET -> CompanionMood.WAITING
        ReflectionDisplayState.UPLOADING -> CompanionMood.THINKING
        ReflectionDisplayState.UPLOAD_COMPLETED -> CompanionMood.WAITING
        ReflectionDisplayState.QUEUED -> CompanionMood.WAITING
        ReflectionDisplayState.ANALYZING -> CompanionMood.THINKING
        ReflectionDisplayState.RESULTS_READY -> CompanionMood.CELEBRATING
        ReflectionDisplayState.TEMPORARY_FAILURE -> CompanionMood.EMPATHETIC
        ReflectionDisplayState.PERMANENT_FAILURE -> CompanionMood.ERROR
        ReflectionDisplayState.AUTH_REQUIRED -> CompanionMood.EMPATHETIC
    }

    val chipLabel = when (displayState) {
        ReflectionDisplayState.SAVED_LOCAL -> "Saved locally"
        ReflectionDisplayState.WAITING_FOR_INTERNET -> "Waiting for internet"
        ReflectionDisplayState.UPLOADING ->
            recording.uploadProgressPercent?.let { "Uploading · $it%" } ?: "Uploading"
        ReflectionDisplayState.UPLOAD_COMPLETED -> "Upload completed"
        ReflectionDisplayState.QUEUED -> "Queued"
        ReflectionDisplayState.ANALYZING -> "Analyzing"
        ReflectionDisplayState.RESULTS_READY -> "Results ready"
        ReflectionDisplayState.TEMPORARY_FAILURE -> "Temporary failure"
        ReflectionDisplayState.PERMANENT_FAILURE -> "Could not complete"
        ReflectionDisplayState.AUTH_REQUIRED -> if (sessionExpired) "Session expired" else "Sign in required"
    }

    val (chipBg, chipFg) = when (displayState) {
        ReflectionDisplayState.RESULTS_READY -> palette.successContainer to palette.onSuccessContainer
        ReflectionDisplayState.UPLOADING,
        ReflectionDisplayState.UPLOAD_COMPLETED,
        ReflectionDisplayState.QUEUED,
        ReflectionDisplayState.ANALYZING -> palette.infoContainer to palette.onInfoContainer
        ReflectionDisplayState.WAITING_FOR_INTERNET,
        ReflectionDisplayState.AUTH_REQUIRED -> palette.warningContainer to palette.onWarningContainer
        ReflectionDisplayState.TEMPORARY_FAILURE,
        ReflectionDisplayState.PERMANENT_FAILURE -> palette.destructiveContainer to palette.destructive
        ReflectionDisplayState.SAVED_LOCAL -> MaterialTheme.colorScheme.surfaceContainer to palette.mutedText
    }

    val message = when (displayState) {
        ReflectionDisplayState.SAVED_LOCAL ->
            "Your reflection is saved safely on this device. Upload when you're ready for coaching feedback."
        ReflectionDisplayState.WAITING_FOR_INTERNET ->
            "Your reflection is safely saved. We'll upload it automatically as soon as your internet connection returns."
        ReflectionDisplayState.UPLOADING ->
            recording.uploadProgressPercent?.let {
                "Uploading your reflection ($it% complete). Keep the app open or let it finish in the background."
            } ?: "Uploading your reflection securely for analysis."
        ReflectionDisplayState.UPLOAD_COMPLETED ->
            "Upload completed. Preparing to place your reflection in the analysis queue."
        ReflectionDisplayState.QUEUED ->
            "Your reflection is safely saved and waiting for its analysis to begin. You can leave the app; we'll keep working on it."
        ReflectionDisplayState.ANALYZING ->
            "Saarthi is reviewing your speech, pauses, and delivery signals. You can leave the app anytime."
        ReflectionDisplayState.RESULTS_READY ->
            "Your reflection analysis is ready. Let's see how you did!"
        ReflectionDisplayState.TEMPORARY_FAILURE ->
            recording.lastError?.takeIf { it.isNotBlank() }
                ?: "The upload or analysis was interrupted. Your local copy is safe — retry whenever you're ready."
        ReflectionDisplayState.PERMANENT_FAILURE ->
            formatPermanentErrorExplanation(recording.serverErrorCode, recording.lastError)
        ReflectionDisplayState.AUTH_REQUIRED ->
            if (sessionExpired) {
                "Your session expired. Sign in again from Profile to upload and analyze this reflection."
            } else {
                "Your reflection is saved safely on this device. Sign in from Profile to unlock cloud analysis."
            }
    }

    AnimatedCard(
        shape = AppShapes.CardHero,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            StatusChip(label = chipLabel, containerColor = chipBg, contentColor = chipFg)
            CompanionCharacter(
                mood = mood,
                size = 84.dp,
                contentDescription = mood.defaultContentDescription()
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            // Real byte progress ONLY when UPLOADING with uploadProgressPercent; never fake AI %!
            if (displayState == ReflectionDisplayState.UPLOADING) {
                val pct = recording.uploadProgressPercent?.coerceIn(0, 100)
                if (pct != null) {
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(AppShapes.Pill)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(AppShapes.Pill)
                    )
                }
            } else if (displayState == ReflectionDisplayState.ANALYZING || isSyncing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(AppShapes.Pill)
                )
            }

            if (displayState == ReflectionDisplayState.PERMANENT_FAILURE && !recording.serverErrorCode.isNullOrBlank()) {
                Text(
                    text = "Error code: ${recording.serverErrorCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
            }

            when (displayState) {
                ReflectionDisplayState.SAVED_LOCAL -> {
                    FutureYouPrimaryButton(
                        text = "Upload & analyze",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRetrySync
                    )
                }
                ReflectionDisplayState.WAITING_FOR_INTERNET -> {
                    FutureYouSecondaryButton(
                        text = "Try upload now",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRetrySync
                    )
                }
                ReflectionDisplayState.UPLOAD_COMPLETED,
                ReflectionDisplayState.QUEUED,
                ReflectionDisplayState.ANALYZING -> {
                    FutureYouSecondaryButton(
                        text = "Check status",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRefreshStatus
                    )
                }
                ReflectionDisplayState.TEMPORARY_FAILURE -> {
                    val alreadyUploaded = !recording.remoteId.isNullOrBlank()
                    if (alreadyUploaded) {
                        FutureYouSecondaryButton(
                            text = "Check status",
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = onRefreshStatus
                        )
                        FutureYouPrimaryButton(
                            text = "Record again",
                            leadingIcon = Icons.Rounded.Mic,
                            onClick = onRecordAgain
                        )
                    } else {
                        FutureYouPrimaryButton(
                            text = "Retry upload",
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = onRetrySync
                        )
                    }
                }
                ReflectionDisplayState.PERMANENT_FAILURE -> {
                    FutureYouPrimaryButton(
                        text = "Record again",
                        leadingIcon = Icons.Rounded.Mic,
                        onClick = onRecordAgain
                    )
                }
                ReflectionDisplayState.AUTH_REQUIRED -> {
                    FutureYouPrimaryButton(
                        text = "Open Profile to sign in",
                        onClick = onOpenProfile
                    )
                }
                ReflectionDisplayState.UPLOADING,
                ReflectionDisplayState.RESULTS_READY -> Unit
            }
        }
    }
}

@Composable
private fun GalleryExportCard(
    recording: Recording,
    isExporting: Boolean,
    exportMessage: String?,
    onRetryExport: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val exportState = runCatching { PublicExportState.valueOf(recording.publicExportState) }
        .getOrDefault(PublicExportState.NOT_STARTED)

    if (exportState == PublicExportState.NOT_APPLICABLE) return

    val statusText = when {
        isExporting || exportState == PublicExportState.EXPORTING -> "Saving copy to Gallery…"
        exportState == PublicExportState.EXPORTED ->
            "Saved to Movies/future-you/${recording.publicExportFileName ?: "reflection.mp4"}"
        exportState == PublicExportState.FAILED ->
            "Couldn't save copy to Gallery (private copy is safe)"
        else ->
            "Private copy saved on this device"
    }

    val tint = when {
        isExporting || exportState == PublicExportState.EXPORTING -> palette.info
        exportState == PublicExportState.EXPORTED -> palette.success
        exportState == PublicExportState.FAILED -> palette.warning
        else -> palette.mutedText
    }

    AnimatedCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.cardPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                if (isExporting || exportState == PublicExportState.EXPORTING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = when (exportState) {
                            PublicExportState.EXPORTED -> Icons.Rounded.CheckCircle
                            PublicExportState.FAILED -> Icons.Rounded.WarningAmber
                            else -> Icons.Rounded.SaveAlt
                        },
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (!isExporting && (exportState == PublicExportState.FAILED || exportState == PublicExportState.NOT_STARTED)) {
                    TextButton(
                        onClick = onRetryExport,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = if (exportState == PublicExportState.FAILED) "Retry save" else "Save",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (!exportMessage.isNullOrBlank()) {
                Text(
                    text = exportMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }
        }
    }
}

@Composable
private fun DetailedSignalsCard(
    parsed: ParsedReflectionAnalysis,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val gestureUnit = parsed.units["gesture_activity"]
        ?: parsed.units["gestureActivity"]
        ?: "shoulder_widths/s"

    AnimatedCard {
        Column(modifier = Modifier.padding(AppSpacing.cardPadding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Detailed Acoustic, Visual & Language Signals",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse detailed signals" else "Expand detailed signals",
                    tint = palette.mutedText
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = AppSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                ) {
                    if (parsed.hasAnyAcousticMetric) {
                        SignalGroupTitle("Acoustic signals")
                        parsed.pitchMeanHz?.let { SignalRow("Pitch mean", "${formatOneDecimal(it)} Hz") }
                        parsed.pitchMedianHz?.let { SignalRow("Pitch median", "${formatOneDecimal(it)} Hz") }
                        parsed.pitchStdHz?.let { SignalRow("Pitch variability (SD)", "${formatOneDecimal(it)} Hz") }
                        parsed.pitchRangeHz?.let { SignalRow("Pitch range", "${formatOneDecimal(it)} Hz") }
                        parsed.hnrDb?.let { SignalRow("Harmonics-to-noise (HNR)", "${formatOneDecimal(it)} dB") }
                        parsed.rmsDbfs?.let { SignalRow("Overall loudness (mic-relative)", "${formatOneDecimal(it)} dBFS") }
                        parsed.speechRmsDbfs?.let { SignalRow("Speech loudness (mic-relative)", "${formatOneDecimal(it)} dBFS") }
                    }

                    if (parsed.hasAnyPauseMetric) {
                        SignalGroupTitle("Pauses")
                        parsed.pauseCount?.let { SignalRow("Pause count", it.toString()) }
                        parsed.pauseRatioPercent?.let { SignalRow("Pause ratio", "${formatOneDecimal(it)} %") }
                        parsed.avgPauseDurationSec?.let { SignalRow("Average pause duration", "${formatTwoDecimals(it)} s") }
                        parsed.maxPauseDurationSec?.let { SignalRow("Longest pause", "${formatTwoDecimals(it)} s") }
                    }

                    if (parsed.hasAnyVisualMetric) {
                        SignalGroupTitle("Visual & framing")
                        parsed.bodyVisibilityPercent?.let { SignalRow("Body visibility", "${formatOneDecimal(it)} %") }
                        parsed.faceVisibilityPercent?.let { SignalRow("Face visibility", "${formatOneDecimal(it)} %") }
                        parsed.postureScore?.let { SignalRow("Posture ratio", formatTwoDecimals(it)) }
                        parsed.shoulderAlignmentScore?.let { SignalRow("Shoulder alignment", "${formatOneDecimal(it)} / 100") }
                        parsed.headPosition?.let { SignalRow("Head position", it) }
                        parsed.framingScore?.let { SignalRow("Framing score", "${formatOneDecimal(it)} / 100") }
                        parsed.gestureActivity?.let { SignalRow("Gesture activity", "${formatTwoDecimals(it)} $gestureUnit") }
                        parsed.landmarkConfidence?.let { SignalRow("Landmark confidence", formatTwoDecimals(it)) }
                        parsed.lightingWarning?.let { SignalRow("Lighting note", it) }
                        parsed.occlusionWarning?.let { SignalRow("Occlusion detected", if (it) "Yes" else "No") }
                    }

                    if (parsed.hasAnyLanguageMetric) {
                        SignalGroupTitle("Language & multimodal")
                        parsed.sentimentLabel?.let {
                            SignalRow("Sentiment (text sentiment)", it)
                        }
                        parsed.sentenceCount?.let { SignalRow("Sentence count", it.toString()) }
                        parsed.avgSentenceLengthWords?.let { SignalRow("Avg sentence length", "${formatOneDecimal(it)} words") }
                        parsed.lexicalDiversityTtr?.let { SignalRow("Lexical diversity (TTR)", formatTwoDecimals(it)) }
                        parsed.responseRelevance?.let { SignalRow("Response relevance", formatTwoDecimals(it)) }
                        parsed.experimentalCoherenceScore?.let {
                            SignalRow("Coherence (experimental)", formatTwoDecimals(it))
                        }
                        parsed.multimodalConsistency?.let {
                            SignalRow("Multimodal consistency (exp.)", formatTwoDecimals(it))
                        }
                        parsed.modalityCoveragePercent?.let {
                            SignalRow("Modality coverage", "${formatOneDecimal(it)} %")
                        }
                    }

                    if (parsed.unavailableReasons.isNotEmpty()) {
                        SignalGroupTitle("Not measured")
                        parsed.unavailableReasons.forEach { (metric, reason) ->
                            SignalRow(
                                label = metric.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                value = "Not measured — $reason",
                                muted = true
                            )
                        }
                    }

                    if (parsed.audioSignalQuality != null || parsed.mediaInfo != null || parsed.extractionDiagnostics.isNotEmpty()) {
                        SignalGroupTitle("Technical diagnostics")
                        parsed.audioSignalQuality?.let { SignalRow("Audio signal quality", it) }
                        parsed.peakDbfs?.let { SignalRow("Audio peak (digital)", "${formatOneDecimal(it)} dBFS") }
                        parsed.noiseFloorDbfs?.let { SignalRow("Noise floor (digital)", "${formatOneDecimal(it)} dBFS") }
                        parsed.snrDb?.let { SignalRow("Estimated SNR", "${formatOneDecimal(it)} dB") }
                        parsed.clippingRatio?.let { SignalRow("Clipping ratio", "${formatTwoDecimals(it * 100f)} %") }
                        parsed.mediaInfo?.let { mi ->
                            mi.videoCodec?.let { SignalRow("Video codec", it) }
                            mi.audioCodec?.let { SignalRow("Audio codec", it) }
                            mi.frameRate?.let { SignalRow("Frame rate", "${formatOneDecimal(it)} fps") }
                            mi.audioSampleRateHz?.let { SignalRow("Sample rate", "$it Hz") }
                            mi.audioChannelCount?.let { SignalRow("Audio channels", it.toString()) }
                        }
                        parsed.extractionDiagnostics.forEach { (k, v) ->
                            SignalRow(
                                label = k.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                value = v,
                                muted = true
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalGroupTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SignalRow(label: String, value: String, muted: Boolean = false) {
    val palette = FutureYouThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(AppSpacing.sm))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (muted) FontWeight.Normal else FontWeight.Medium
            ),
            color = if (muted) palette.mutedText else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun WpmTimelineChartCard(buckets: List<TimelineBucketUi>) {
    val palette = FutureYouThemeTokens.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val targetBandColor = palette.success.copy(alpha = 0.16f)
    val outOfBandColor = palette.warning
    val axisColor = MaterialTheme.colorScheme.outlineVariant
    val maxWpm = remember(buckets) {
        maxOf(buckets.mapNotNull { it.wpm }.maxOrNull() ?: 0f, 180f)
    }

    AnimatedCard {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Speaking-speed timeline", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Band: 120–160 WPM",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val h = size.height
                val w = size.width
                val topBandY = h * (1f - (WPM_TARGET_MAX / maxWpm).coerceIn(0f, 1f))
                val bottomBandY = h * (1f - (WPM_TARGET_MIN / maxWpm).coerceIn(0f, 1f))
                drawRect(
                    color = targetBandColor,
                    topLeft = Offset(0f, topBandY),
                    size = Size(w, (bottomBandY - topBandY).coerceAtLeast(2f))
                )
                drawLine(
                    color = axisColor,
                    start = Offset(0f, h),
                    end = Offset(w, h),
                    strokeWidth = 2f
                )

                val count = buckets.size
                val slotW = w / count.coerceAtLeast(1)
                val barW = (slotW * 0.56f).coerceIn(8f, 36f)
                buckets.forEachIndexed { idx, bucket ->
                    val wpm = bucket.wpm ?: return@forEachIndexed
                    val ratio = (wpm / maxWpm).coerceIn(0.04f, 1f)
                    val barH = h * ratio
                    val x = idx * slotW + (slotW - barW) / 2f
                    val barColor = if (wpm in WPM_TARGET_MIN..WPM_TARGET_MAX) primaryColor else outOfBandColor
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buckets.first().timeLabel,
                    style = NumericTextStyles.Caption,
                    color = palette.mutedText
                )
                Text(
                    text = "${buckets.size} measured windows",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedText
                )
                Text(
                    text = buckets.last().timeLabel,
                    style = NumericTextStyles.Caption,
                    color = palette.mutedText
                )
            }
        }
    }
}

@Composable
private fun PreviousComparisonCard(
    comparison: PreviousReflectionComparison,
    previousDateLabel: String
) {
    val palette = FutureYouThemeTokens.colors
    AnimatedCard {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Text(
                text = "Compared to previous ($previousDateLabel)",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                DeltaChipColumn(
                    label = "Score",
                    value = comparison.scoreDelta?.let { formatSignedInt(it) } ?: "—",
                    positive = comparison.scoreDelta?.let { it > 0 },
                    modifier = Modifier.weight(1f)
                )
                DeltaChipColumn(
                    label = "Speed (WPM)",
                    value = comparison.wpmDelta?.let { formatSignedInt(it.toInt()) } ?: "—",
                    positive = null,
                    modifier = Modifier.weight(1f)
                )
                DeltaChipColumn(
                    label = "Fillers",
                    value = comparison.fillersDelta?.let { formatSignedInt(it) } ?: "—",
                    positive = comparison.fillersDelta?.let { it < 0 },
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Previous values: score ${comparison.previousScore ?: "—"}, " +
                    "speed ${comparison.previousWpm?.let { "${it.toInt()} WPM" } ?: "—"}, " +
                    "fillers ${comparison.previousFillers ?: "—"}.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
        }
    }
}

@Composable
private fun DeltaChipColumn(
    label: String,
    value: String,
    positive: Boolean?,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    val color = when (positive) {
        true -> palette.success
        false -> palette.warning
        null -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = AppShapes.OptionRow,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = NumericTextStyles.StatMedium,
                color = color,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReflectionUriVideoPlayer(
    uriString: String,
    modifier: Modifier = Modifier,
    onPlaybackError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPlaybackError by rememberUpdatedState(onPlaybackError)
    var exoPlayer by remember(uriString) { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(uriString, lifecycleOwner) {
        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull()
        if (parsedUri == null || parsedUri.scheme.isNullOrBlank()) {
            latestOnPlaybackError("Video URI is invalid.")
            return@DisposableEffect onDispose { exoPlayer = null }
        }

        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                latestOnPlaybackError(error.message ?: "Unable to play video.")
            }
        }

        val player = ExoPlayer.Builder(context).build().apply {
            addListener(listener)
            setMediaItem(MediaItem.fromUri(parsedUri))
            prepare()
        }
        exoPlayer = player

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
            exoPlayer = null
        }
    }

    AndroidView(
        factory = { ctx ->
            val inflated = android.view.LayoutInflater.from(ctx)
                .inflate(com.yash.futureyou.R.layout.view_texture_player, null, false) as PlayerView
            inflated.apply {
                useController = true
                player = exoPlayer
            }
        },
        update = { view ->
            view.player = exoPlayer
        },
        modifier = modifier
    )
}

@Composable
private fun TakeawayRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(26.dp)
                .background(tint.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatPermanentErrorExplanation(errorCode: String?, rawMessage: String?): String {
    val cleanRaw = rawMessage?.takeIf { it.isNotBlank() }
    return when (errorCode?.uppercase(Locale.US)) {
        "LOCAL_FILE_MISSING" ->
            "The saved media file could not be found on this device. Please record a new reflection."
        "FILE_TOO_LARGE", "PAYLOAD_TOO_LARGE" ->
            "This recording exceeded the upload size limit. Try recording a shorter reflection."
        "UNSUPPORTED_MEDIA", "INVALID_MEDIA", "INVALID_CONTAINER" ->
            "This file format could not be processed by the analysis server. Please record again."
        "DURATION_TOO_LONG" ->
            "This reflection exceeded the maximum supported duration. Try a shorter take."
        "NOT_FOUND" ->
            "This analysis job is no longer available on the server. Record a new take to analyze again."
        else ->
            cleanRaw ?: "This reflection could not be analyzed. Record a fresh take to try again."
    }
}

private fun buildShareSummary(
    rec: Recording,
    parsed: ParsedReflectionAnalysis,
    isResultsReady: Boolean
): String = buildString {
    append("The Future You Reflection (${formatMmSs(rec.durationSeconds)})\n")
    append("Prompt: ${rec.prompt}")
    if (isResultsReady) {
        rec.overallScore?.let { append("\nOverall Score: $it/100") }
        rec.clarityScore?.let { append("\nClarity: $it/100") }
        rec.pacingScore?.let { append("\nPacing: $it/100") }
        rec.confidenceScore?.let { append("\nConfidence (posture-backed): $it/100") }
        rec.toneScore?.let { append("\nTone (text sentiment): $it/100") }
        rec.energyScore?.let { append("\nEnergy (dBFS / mic-gain): $it/100") }
        rec.structureScore?.let { append("\nStructure: $it/100") }
        if (rec.wordsPerMinute > 0f) {
            append("\nSpeaking speed: ${rec.wordsPerMinute.toInt()} WPM (target 120–160 WPM)")
        }
        append("\nFiller words: ${rec.fillerWordsCount}")
        parsed.fillerPerMinute?.let { append(" (${formatOneDecimal(it)}/min)") }
        append("\nStutters: ${rec.stutterCount}")
        if (rec.strengths.isNotEmpty()) {
            append("\n\nStrengths:\n")
            rec.strengths.forEach { append("• $it\n") }
        }
        if (rec.improvements.isNotEmpty()) {
            append("\nNext focus:\n")
            rec.improvements.forEach { append("• $it\n") }
        }
        if (rec.transcript.isNotBlank()) {
            append("\nTranscript:\n${rec.transcript}")
        }
    }
}

private fun hasPostNotificationsPermission(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false
    }
    return NotificationManagerCompat.from(context).areNotificationsEnabled()
}

private fun formatMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.toInt()} KB"
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun formatOneDecimal(value: Float): String =
    String.format(Locale.US, "%.1f", value)

private fun formatTwoDecimals(value: Float): String =
    String.format(Locale.US, "%.2f", value)

private fun formatSignedInt(value: Int): String =
    if (value > 0) "+$value" else value.toString()
