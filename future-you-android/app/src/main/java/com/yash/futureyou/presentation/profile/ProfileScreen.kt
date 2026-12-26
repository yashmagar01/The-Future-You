package com.yash.futureyou.presentation.profile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.BuildConfig
import com.yash.futureyou.data.permissions.AppPermissionId
import com.yash.futureyou.data.permissions.PermissionGrantStatus
import com.yash.futureyou.data.permissions.PermissionRegistry
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.GoogleCredentialOutcome
import com.yash.futureyou.data.remote.GoogleCredentialSignInManager
import com.yash.futureyou.domain.util.StreakCalculator
import com.yash.futureyou.presentation.auth.GoogleSignInButton
import com.yash.futureyou.presentation.components.AnimatedBackground
import kotlinx.coroutines.launch
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.FutureYouSecondaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.designsystem.ThemeMode
import com.yash.futureyou.presentation.viewmodel.ProfileViewModel

@Composable
fun ProfileScreen(
    onClose: (() -> Unit)? = null,
    onResetOnboarding: () -> Unit = {},
    onOpenProgress: (() -> Unit)? = null,
    onOpenAuth: (() -> Unit)? = null,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val averageScore by viewModel.averageScore.collectAsStateWithLifecycle()
    val totalRecordings by viewModel.totalRecordings.collectAsStateWithLifecycle()
    val totalDurationSeconds by viewModel.totalDurationSeconds.collectAsStateWithLifecycle()
    val streakStats by viewModel.streakStats.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val endpointMode by viewModel.endpointMode.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dailyGoalMinutes by viewModel.dailyGoalMinutes.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val notifyAnalysisReady by viewModel.notifyAnalysisReady.collectAsStateWithLifecycle()
    val notifyFailures by viewModel.notifyFailures.collectAsStateWithLifecycle()
    val notifyUploadStatus by viewModel.notifyUploadStatus.collectAsStateWithLifecycle()
    val authMessage by viewModel.authMessage.collectAsStateWithLifecycle()
    val isSigningIn by viewModel.isSigningIn.collectAsStateWithLifecycle()
    val isGoogleSigningIn by viewModel.isGoogleSigningIn.collectAsStateWithLifecycle()

    var hasOsNotificationPermission by remember(context) {
        mutableStateOf(checkNotificationsPermitted(context))
    }
    var permissionSnapshot by remember(context) {
        mutableStateOf(
            PermissionRegistry.buildSnapshot(
                sdkInt = Build.VERSION.SDK_INT,
                grantedMap = AppPermissionId.entries.associateWith { PermissionRegistry.isGranted(context, it) }
            )
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOsNotificationPermission = checkNotificationsPermitted(context)
                permissionSnapshot = PermissionRegistry.buildSnapshot(
                    sdkInt = Build.VERSION.SDK_INT,
                    grantedMap = AppPermissionId.entries.associateWith { PermissionRegistry.isGranted(context, it) }
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsNotificationPermission = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        permissionSnapshot = PermissionRegistry.buildSnapshot(
            sdkInt = Build.VERSION.SDK_INT,
            grantedMap = AppPermissionId.entries.associateWith { PermissionRegistry.isGranted(context, it) }
        )
    }

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showSyncInfoDialog by remember { mutableStateOf(false) }
    var showConnectionInfoDialog by remember { mutableStateOf(false) }
    var showDeveloperOptions by remember { mutableStateOf(false) }

    val bottomNavClearance = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 98.dp

    AnimatedBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(
                start = AppSpacing.screenHorizontal,
                end = AppSpacing.screenHorizontal,
                top = AppSpacing.smPlus,
                bottom = bottomNavClearance
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (onClose != null) {
                        FutureYouIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close profile",
                            onClick = onClose,
                            size = 44.dp
                        )
                    }
                }
            }

            // Identity Card
            item {
                val p = profile
                val initials = (p?.displayName?.takeIf { it.isNotBlank() }?.take(2) ?: "FY").uppercase()
                AnimatedCard(shape = AppShapes.CardHero) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .background(palette.brandPrimarySoft, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = NumericTextStyles.StatLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = p?.displayName?.ifBlank { p.role.ifBlank { "Future You Speaker" } } ?: "Future You Speaker",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = p?.primaryGoal?.ifBlank {
                                    sessionState.email ?: "Local profile on this device"
                                } ?: (sessionState.email ?: "Local profile on this device"),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                            StatusChip(
                                label = when {
                                    sessionState.isSignedIn -> "Cloud connected"
                                    sessionState.sessionExpired -> "Session expired"
                                    else -> "Local mode"
                                },
                                containerColor = when {
                                    sessionState.isSignedIn -> palette.successContainer
                                    sessionState.sessionExpired -> palette.warningContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                                contentColor = when {
                                    sessionState.isSignedIn -> palette.onSuccessContainer
                                    sessionState.sessionExpired -> palette.onWarningContainer
                                    else -> palette.mutedText
                                }
                            )
                        }
                    }
                }
            }

            // Reactive Stats Card (always computed from live Room Flow!)
            item {
                AnimatedCard {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        Text("Your stats", style = MaterialTheme.typography.titleMedium, color = palette.mutedText)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            ProfileStatColumn("Sessions", totalRecordings.toString())
                            ProfileStatColumn("Time", StreakCalculator.formatDurationCompact(totalDurationSeconds))
                            ProfileStatColumn("Streak", "${streakStats.currentStreak}d")
                            ProfileStatColumn("Avg", averageScore?.toString() ?: "—")
                        }
                        if (onOpenProgress != null) {
                            Spacer(Modifier.height(4.dp))
                            FutureYouSecondaryButton(
                                text = "View full progress & history",
                                onClick = onOpenProgress
                            )
                        }
                    }
                }
            }

            // Appearance (Light / Dark / System)
            item {
                AnimatedCard {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Text("Appearance", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            ThemeOptionPill(
                                label = "Light",
                                icon = Icons.Rounded.LightMode,
                                selected = themeMode == ThemeMode.LIGHT,
                                onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                                modifier = Modifier.weight(1f)
                            )
                            ThemeOptionPill(
                                label = "Dark",
                                icon = Icons.Rounded.DarkMode,
                                selected = themeMode == ThemeMode.DARK,
                                onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                                modifier = Modifier.weight(1f)
                            )
                            ThemeOptionPill(
                                label = "System",
                                icon = Icons.Rounded.SettingsBrightness,
                                selected = themeMode == ThemeMode.SYSTEM,
                                onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Daily Practice Goal
            item {
                AnimatedCard {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daily practice goal", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "$dailyGoalMinutes min",
                                style = NumericTextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            listOf(2, 5, 10, 15).forEach { mins ->
                                val selected = dailyGoalMinutes == mins
                                Surface(
                                    shape = AppShapes.Pill,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(AppShapes.Pill)
                                        .clickable { viewModel.setDailyGoalMinutes(mins) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${mins}m",
                                            style = NumericTextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Notifications settings
            item {
                AnimatedCard {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Icon(
                                imageVector = if (hasOsNotificationPermission && notificationsEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                contentDescription = null,
                                tint = if (hasOsNotificationPermission && notificationsEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    palette.mutedText
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Notifications", style = MaterialTheme.typography.titleLarge)
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasOsNotificationPermission) {
                            Surface(
                                shape = AppShapes.OptionRow,
                                color = palette.warningContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                ) {
                                    Text(
                                        text = "Notifications are blocked on this device. Allow them so Saarthi can let you know when your reflection analysis is ready.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onWarningContainer
                                    )
                                    FutureYouPrimaryButton(
                                        text = "Allow notifications",
                                        height = 48.dp,
                                        onClick = {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    )
                                }
                            }
                        }

                        NotificationToggleRow(
                            title = "Push notifications",
                            subtitle = "Allow updates from Saarthi about your reflections",
                            checked = notificationsEnabled,
                            enabled = true,
                            onCheckedChange = viewModel::setNotificationsEnabled
                        )
                        HorizontalDivider(color = palette.subtleDivider)
                        NotificationToggleRow(
                            title = "Analysis ready",
                            subtitle = "Notify me when my coaching report is ready",
                            checked = notifyAnalysisReady,
                            enabled = notificationsEnabled,
                            onCheckedChange = viewModel::setNotifyAnalysisReady
                        )
                        HorizontalDivider(color = palette.subtleDivider)
                        NotificationToggleRow(
                            title = "Action required & failures",
                            subtitle = "Notify me if an upload needs sign-in or a retry",
                            checked = notifyFailures,
                            enabled = notificationsEnabled,
                            onCheckedChange = viewModel::setNotifyFailures
                        )
                        HorizontalDivider(color = palette.subtleDivider)
                        NotificationToggleRow(
                            title = "Upload status updates",
                            subtitle = "Show optional updates when background uploads complete",
                            checked = notifyUploadStatus,
                            enabled = notificationsEnabled,
                            onCheckedChange = viewModel::setNotifyUploadStatus
                        )
                    }
                }
            }

            // App permissions (central PermissionRegistry + Settings recovery)
            item {
                AnimatedCard {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Text("App permissions", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Device permissions are separate from your Google sign-in. Video import uses Android Photo Picker and does not need gallery permission.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                        permissionSnapshot.items.forEachIndexed { index, item ->
                            if (index > 0) {
                                HorizontalDivider(color = palette.subtleDivider)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.spec.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.spec.featureScope,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedText
                                    )
                                }
                                StatusChip(
                                    label = when (item.status) {
                                        PermissionGrantStatus.GRANTED -> "Allowed"
                                        PermissionGrantStatus.PERMANENTLY_DENIED -> "Blocked"
                                        PermissionGrantStatus.DENIED -> "Not allowed"
                                        PermissionGrantStatus.NOT_REQUIRED -> "Optional"
                                    },
                                    containerColor = if (item.status == PermissionGrantStatus.GRANTED) {
                                        palette.successContainer
                                    } else {
                                        palette.warningContainer
                                    },
                                    contentColor = if (item.status == PermissionGrantStatus.GRANTED) {
                                        palette.onSuccessContainer
                                    } else {
                                        palette.onWarningContainer
                                    }
                                )
                            }
                        }
                        if (!permissionSnapshot.allCaptureGranted || !hasOsNotificationPermission) {
                            Spacer(Modifier.height(4.dp))
                            FutureYouSecondaryButton(
                                text = "Open Android Settings",
                                onClick = {
                                    context.startActivity(PermissionRegistry.openAppSettingsIntent(context))
                                }
                            )
                        }
                    }
                }
            }

            // Onboarding Preferences
            profile?.let { p ->
                item {
                    AnimatedCard {
                        Column(
                            modifier = Modifier.padding(AppSpacing.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Text("Speaking preferences", style = MaterialTheme.typography.titleLarge)
                            SettingsRow("Role", p.role.ifBlank { "Not set" })
                            HorizontalDivider(color = palette.subtleDivider)
                            SettingsRow("Goal", p.primaryGoal.ifBlank { "Not set" })
                            HorizontalDivider(color = palette.subtleDivider)
                            SettingsRow("Style", p.speakingStyle.ifBlank { "Not set" })
                            HorizontalDivider(color = palette.subtleDivider)
                            SettingsRow("Languages", p.languages.joinToString(", ").ifBlank { "Not set" })
                            Spacer(Modifier.height(4.dp))
                            FutureYouSecondaryButton(
                                text = "Update onboarding goals",
                                onClick = onResetOnboarding
                            )
                        }
                    }
                }
            }

            // Cloud Sync Account (honest auth messaging!)
            item {
                AnimatedCard {
                    Column(
                        modifier = Modifier.padding(AppSpacing.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Account & sync", style = MaterialTheme.typography.titleLarge)
                            IconButton(onClick = { showSyncInfoDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "About cloud sync",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (sessionState.isSignedIn) {
                            Text(
                                text = "Signed in as ${sessionState.displayName ?: sessionState.email ?: "Authenticated member"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            sessionState.email?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
                                )
                            }
                            FutureYouSecondaryButton(
                                text = "Sign out",
                                isDestructive = true,
                                onClick = { viewModel.signOut(context) }
                            )
                        } else {
                            Text(
                                text = if (sessionState.sessionExpired) {
                                    "Your previous session expired. Sign in again to resume cloud sync and uploads."
                                } else {
                                    "Sign in with Google or email to sync Learn progress, Play scores, and recording analysis with the website."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (sessionState.sessionExpired) palette.destructive else palette.mutedText
                            )
                            GoogleSignInButton(
                                isLoading = isGoogleSigningIn,
                                enabled = !isSigningIn && !isGoogleSigningIn,
                                onClick = {
                                    scope.launch {
                                        viewModel.setGoogleSigningIn(true)
                                        when (val outcome = GoogleCredentialSignInManager.requestGoogleIdToken(context)) {
                                            is GoogleCredentialOutcome.Success -> {
                                                viewModel.completeGoogleSignIn(
                                                    idToken = outcome.idToken,
                                                    rawNonce = outcome.rawNonce,
                                                    fallbackDisplayName = outcome.displayName,
                                                    fallbackAvatarUrl = outcome.avatarUrl
                                                )
                                            }
                                            GoogleCredentialOutcome.Cancelled -> {
                                                viewModel.reportGoogleOutcomeMessage("Google sign-in was cancelled.")
                                            }
                                            is GoogleCredentialOutcome.NotConfigured -> {
                                                viewModel.reportGoogleOutcomeMessage(outcome.message)
                                            }
                                            is GoogleCredentialOutcome.Failure -> {
                                                viewModel.reportGoogleOutcomeMessage(outcome.message)
                                            }
                                        }
                                    }
                                }
                            )
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                cursorColor = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("Email") },
                                placeholder = { Text("your.email@example.com") },
                                singleLine = true,
                                shape = AppShapes.Input,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Password") },
                                placeholder = { Text("Enter your password") },
                                singleLine = true,
                                shape = AppShapes.Input,
                                colors = fieldColors,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            contentDescription = if (showPassword) "Hide password" else "Show password",
                                            tint = if (showPassword) MaterialTheme.colorScheme.primary else palette.mutedText
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            FutureYouPrimaryButton(
                                text = if (isSigningIn) "Signing in..." else "Sign in with email",
                                enabled = !isSigningIn && !isGoogleSigningIn && emailInput.isNotBlank() && passwordInput.isNotBlank(),
                                onClick = { viewModel.signIn(emailInput, passwordInput) }
                            )
                            if (onOpenAuth != null) {
                                FutureYouSecondaryButton(
                                    text = "Open full sign-in screen",
                                    onClick = onOpenAuth
                                )
                            }
                        }
                        if (!authMessage.isNullOrBlank()) {
                            Text(
                                text = authMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                        }
                    }
                }
            }

            // Connection settings (plain-language abstraction with developer controls tucked away)
            if (BuildConfig.DEBUG) {
                item {
                    val activeConnectionLabel = when (endpointMode) {
                        EndpointMode.DEFAULT -> "Automatic (recommended)"
                        EndpointMode.EMULATOR -> "Test emulator connection"
                        EndpointMode.PHYSICAL_DEVICE -> "Local Wi-Fi device"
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Connection settings",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Current mode: $activeConnectionLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedText
                                    )
                                }
                                IconButton(onClick = { showConnectionInfoDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "About connection settings",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Choose how the app connects to its learning services. Most users should keep this on Automatic.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                            Surface(
                                shape = AppShapes.OptionRow,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppShapes.OptionRow)
                                    .clickable { showDeveloperOptions = !showDeveloperOptions }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Advanced developer options",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.mutedText
                                    )
                                    Icon(
                                        imageVector = if (showDeveloperOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (showDeveloperOptions) "Hide developer options" else "Show developer options",
                                        tint = palette.mutedText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (showDeveloperOptions) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                ) {
                                    listOf(
                                        EndpointMode.DEFAULT to "Automatic",
                                        EndpointMode.EMULATOR to "Emulator",
                                        EndpointMode.PHYSICAL_DEVICE to "Local Device"
                                    ).forEach { (mode, label) ->
                                        val selected = endpointMode == mode
                                        Surface(
                                            shape = AppShapes.Pill,
                                            color = if (selected) palette.brandPrimarySoft else MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(AppShapes.Pill)
                                                .clickable { viewModel.setEndpointMode(mode) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Only change this if a developer asked you to connect to a local test server.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
                                )
                            }
                        }
                    }
                }
            }

            // Privacy Note
            item {
                AnimatedCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Your account stays private and encrypted. Recordings stay on your device unless you choose to sync or delete them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                }
            }
        }
    }

    if (showSyncInfoDialog) {
        AlertDialog(
            onDismissRequest = { showSyncInfoDialog = false },
            title = { Text("Why sign in?") },
            text = {
                Text(
                    "Signing in keeps your Learn lessons, Play scores, and speaking recordings synced across your phone and the website."
                )
            },
            confirmButton = {
                TextButton(onClick = { showSyncInfoDialog = false }) {
                    Text("Got it", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showConnectionInfoDialog) {
        AlertDialog(
            onDismissRequest = { showConnectionInfoDialog = false },
            title = { Text("About connection settings") },
            text = {
                Text(
                    "This setting controls how the app reaches its learning and speech services.\n\n" +
                        "• Automatic (recommended): Uses the standard service connection.\n" +
                        "• Emulator: For developers testing on an Android emulator.\n" +
                        "• Local Device: For developers testing with a computer on the same Wi-Fi network.\n\n" +
                        "If you're not sure, leave it on Automatic."
                )
            },
            confirmButton = {
                TextButton(onClick = { showConnectionInfoDialog = false }) {
                    Text("Got it", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@Composable
private fun ThemeOptionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = FutureYouThemeTokens.colors
    Surface(
        shape = AppShapes.OptionRow,
        color = if (selected) palette.selectedCardFill else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .height(56.dp)
            .clip(AppShapes.OptionRow)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else palette.mutedText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RowScope.ProfileStatColumn(label: String, value: String) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = NumericTextStyles.StatMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = FutureYouThemeTokens.colors.mutedText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SettingsRow(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium, color = FutureYouThemeTokens.colors.mutedText)
        Spacer(Modifier.width(AppSpacing.sm))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else palette.mutedText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
        }
        Switch(
            checked = checked && enabled,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun checkNotificationsPermitted(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false
    }
    return NotificationManagerCompat.from(context).areNotificationsEnabled()
}
