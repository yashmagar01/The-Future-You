package com.yash.futureyou.presentation.permissions

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.yash.futureyou.data.permissions.AppPermissionId
import com.yash.futureyou.data.permissions.AppPermissionManager
import com.yash.futureyou.data.permissions.PermissionGrantStatus
import com.yash.futureyou.data.permissions.PermissionItemState
import com.yash.futureyou.data.permissions.PermissionRegistry
import com.yash.futureyou.data.permissions.PermissionSnapshot
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.components.defaultContentDescription
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PermissionOnboardingViewModel @Inject constructor(
    val permissionManager: AppPermissionManager,
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _requestedIds = MutableStateFlow<Set<AppPermissionId>>(emptySet())
    val requestedIds: StateFlow<Set<AppPermissionId>> = _requestedIds.asStateFlow()

    val snapshot: StateFlow<PermissionSnapshot> = permissionManager.snapshot

    init {
        viewModelScope.launch {
            _requestedIds.value = appPreferences.requestedPermissions.first()
            permissionManager.refresh(requestedBefore = _requestedIds.value)
        }
    }

    fun refresh(activity: Activity?) {
        permissionManager.refresh(activity = activity, requestedBefore = _requestedIds.value)
    }

    fun recordRequested(ids: Set<AppPermissionId>, activity: Activity?) {
        viewModelScope.launch {
            appPreferences.recordPermissionsRequested(ids)
            val merged = _requestedIds.value + ids
            _requestedIds.value = merged
            permissionManager.refresh(activity = activity, requestedBefore = merged)
        }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            appPreferences.markPermissionOnboardingCompleted()
            onDone()
        }
    }
}

@Composable
fun PermissionOnboardingScreen(
    onComplete: () -> Unit,
    viewModel: PermissionOnboardingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = FutureYouThemeTokens.colors
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()

    val captureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.recordRequested(
            setOf(AppPermissionId.CAMERA, AppPermissionId.MICROPHONE),
            activity
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.recordRequested(setOf(AppPermissionId.NOTIFICATIONS), activity)
    }

    LaunchedEffect(Unit) {
        viewModel.refresh(activity)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh(activity)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showNotificationsButton = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        snapshot.notifications == PermissionGrantStatus.DENIED

    AnimatedBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                Spacer(Modifier.height(AppSpacing.sm))
                CompanionCharacter(
                    mood = if (snapshot.allCaptureGranted) CompanionMood.CELEBRATING else CompanionMood.WELCOMING,
                    size = 92.dp,
                    contentDescription = CompanionMood.WELCOMING.defaultContentDescription()
                )
                Text(
                    text = "Set up your coaching studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Signing in verifies your account — Android keeps your camera, microphone, and notifications private until you choose to allow them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText,
                    textAlign = TextAlign.Center
                )

                snapshot.items.forEach { item ->
                    PermissionOnboardingRow(item = item)
                }

                if (snapshot.hasPermanentDenial) {
                    AnimatedCard {
                        Column(
                            modifier = Modifier.padding(AppSpacing.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Text(
                                text = "Turned off in Android Settings",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.warning
                            )
                            Text(
                                text = "You can re-enable declined permissions anytime in App info → Permissions. We'll refresh automatically when you come back.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                            FutureYouSecondaryButton(
                                text = "Open Android Settings",
                                leadingIcon = Icons.Rounded.Settings,
                                onClick = { context.startActivity(viewModel.permissionManager.openAppSettingsIntent()) }
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                when {
                    !snapshot.allCaptureGranted -> {
                        val canPromptCapture = snapshot.camera == PermissionGrantStatus.DENIED ||
                            snapshot.microphone == PermissionGrantStatus.DENIED
                        if (canPromptCapture) {
                            FutureYouPrimaryButton(
                                text = "Allow Camera & Microphone",
                                leadingIcon = Icons.Rounded.Videocam,
                                onClick = {
                                    captureLauncher.launch(PermissionRegistry.capturePermissions())
                                }
                            )
                        }
                        if (snapshot.hasPermanentDenial) {
                            FutureYouSecondaryButton(
                                text = "Open Settings",
                                leadingIcon = Icons.Rounded.Settings,
                                onClick = {
                                    context.startActivity(viewModel.permissionManager.openAppSettingsIntent())
                                }
                            )
                        }
                    }
                    showNotificationsButton -> {
                        FutureYouPrimaryButton(
                            text = "Allow Notifications",
                            leadingIcon = Icons.Rounded.NotificationsActive,
                            onClick = {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        )
                    }
                    else -> {
                        FutureYouPrimaryButton(
                            text = "Continue to The Future You",
                            leadingIcon = Icons.Rounded.CheckCircle,
                            onClick = { viewModel.completeOnboarding(onComplete) }
                        )
                    }
                }

                if (!snapshot.allCaptureGranted || showNotificationsButton) {
                    TextButton(
                        onClick = { viewModel.completeOnboarding(onComplete) },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (snapshot.allCaptureGranted) "Skip notifications for now" else "Maybe later",
                            color = palette.mutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionOnboardingRow(item: PermissionItemState) {
    val palette = FutureYouThemeTokens.colors
    val icon = when (item.spec.id) {
        AppPermissionId.CAMERA -> Icons.Rounded.Videocam
        AppPermissionId.MICROPHONE -> Icons.Rounded.Mic
        AppPermissionId.NOTIFICATIONS -> Icons.Rounded.NotificationsActive
    }
    val (label, bg, fg) = when (item.status) {
        PermissionGrantStatus.GRANTED ->
            Triple("Allowed", palette.successContainer, palette.onSuccessContainer)
        PermissionGrantStatus.PERMANENTLY_DENIED ->
            Triple("In Settings", palette.warningContainer, palette.onWarningContainer)
        PermissionGrantStatus.DENIED ->
            Triple(if (item.spec.isOptional) "Optional" else "Needed", palette.infoContainer, palette.onInfoContainer)
        PermissionGrantStatus.NOT_REQUIRED ->
            Triple("Not needed", MaterialTheme.colorScheme.surfaceContainerLow, palette.mutedText)
    }

    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(palette.brandPrimarySoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.spec.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusChip(label = label, containerColor = bg, contentColor = fg)
                }
                Text(
                    text = item.spec.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
                Text(
                    text = item.spec.featureScope,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
