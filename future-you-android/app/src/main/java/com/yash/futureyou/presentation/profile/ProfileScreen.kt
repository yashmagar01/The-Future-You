package com.yash.futureyou.presentation.profile

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.BuildConfig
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
    val authMessage by viewModel.authMessage.collectAsStateWithLifecycle()
    val isSigningIn by viewModel.isSigningIn.collectAsStateWithLifecycle()
    val isGoogleSigningIn by viewModel.isGoogleSigningIn.collectAsStateWithLifecycle()

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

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
                        Text("Cloud sync account", style = MaterialTheme.typography.titleLarge)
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
                            sessionState.userId?.let { uuid ->
                                Text(
                                    text = "Supabase ID: ${uuid.take(8)}…${uuid.takeLast(4)}",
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
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text("Email") },
                                singleLine = true,
                                shape = AppShapes.Input,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Password") },
                                singleLine = true,
                                shape = AppShapes.Input,
                                visualTransformation = PasswordVisualTransformation(),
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

            // Debug Endpoint Switcher
            if (BuildConfig.DEBUG) {
                item {
                    AnimatedCard {
                        Column(
                            modifier = Modifier.padding(AppSpacing.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            Text("Debug backend target", style = MaterialTheme.typography.titleMedium, color = palette.mutedText)
                            Text(
                                text = "Active mode: ${endpointMode.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                listOf(
                                    EndpointMode.DEFAULT to "Default",
                                    EndpointMode.EMULATOR to "Emulator",
                                    EndpointMode.PHYSICAL_DEVICE to "Device"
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
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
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
                            text = "Auth tokens are encrypted with Android Keystore and audio recordings stay in private app storage until you sync or delete them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                    }
                }
            }
        }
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
