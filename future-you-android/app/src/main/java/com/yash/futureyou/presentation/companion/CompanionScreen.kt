package com.yash.futureyou.presentation.companion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.data.preferences.CompanionMessageRecord
import com.yash.futureyou.presentation.components.AnimatedBackground
import com.yash.futureyou.presentation.components.AnimatedCard
import com.yash.futureyou.presentation.components.CompanionCharacter
import com.yash.futureyou.presentation.components.CompanionMood
import com.yash.futureyou.presentation.components.FutureYouIconButton
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import com.yash.futureyou.presentation.designsystem.NumericTextStyles
import com.yash.futureyou.presentation.designsystem.rememberAnimationsEnabled
import com.yash.futureyou.presentation.viewmodel.CompanionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CompanionScreen(
    onOpenProfile: () -> Unit,
    viewModel: CompanionViewModel = hiltViewModel()
) {
    val palette = FutureYouThemeTokens.colors
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val mood by viewModel.mood.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val latestRecording by viewModel.latestRecording.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    val quickPrompts = remember(profile, latestRecording) {
        val goalText = profile?.primaryGoal?.takeIf { it.isNotBlank() }
        buildList {
            if (latestRecording?.overallScore != null) {
                add("Review my last recording (${latestRecording!!.overallScore}/100) and give me one clear drill.")
            } else {
                add("Help me structure a calm 60-second reflection for today.")
            }
            if (goalText != null) {
                add("Give me a short speaking exercise for my goal: $goalText.")
            } else {
                add("How can I sound calmer and pause naturally instead of using filler words?")
            }
            add("Help me practice opening a presentation with confidence.")
            add("Ask me one interview question to practice out loud.")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshContextGreeting()
    }

    LaunchedEffect(messages.size, isSending) {
        val total = messages.size + if (isSending) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val statusText = when {
        isSending -> "Thinking..."
        mood == CompanionMood.SPEAKING -> "Responding"
        !sessionState.isSignedIn -> "Sign in required for live AI replies"
        mood == CompanionMood.ERROR -> "Backend unavailable"
        else -> "Personal speaking coach"
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear chat history?") },
            text = { Text("This removes your saved messages from this device and starts a fresh coaching session.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    showClearDialog = false
                }) {
                    Text("Clear", color = palette.destructive)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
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
                .imePadding()
                .then(if (isKeyboardOpen) Modifier else Modifier.padding(bottom = 86.dp))
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
            ) {
                CompanionCharacter(mood = mood, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Coach",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!sessionState.isSignedIn || mood == CompanionMood.ERROR) palette.warning else palette.mutedText
                    )
                }
                if (messages.isNotEmpty()) {
                    FutureYouIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear chat history",
                        onClick = { showClearDialog = true },
                        size = 44.dp
                    )
                }
            }

            // Honest sign-in banner when user has no active session
            AnimatedVisibility(visible = !sessionState.isSignedIn) {
                AnimatedCard(
                    onClick = onOpenProfile,
                    containerColor = palette.warningContainer,
                    borderColor = palette.warning.copy(alpha = 0.35f),
                    modifier = Modifier
                        .padding(horizontal = AppSpacing.screenHorizontal)
                        .padding(bottom = AppSpacing.sm)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = palette.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (sessionState.sessionExpired) {
                                "Your session expired. Sign in from Profile to continue chatting."
                            } else {
                                "Not signed in. Sign in from Profile to connect to live AI coaching."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.onWarningContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.warning
                        )
                    }
                }
            }

            // Message feed or welcoming empty state
            if (messages.isEmpty() && !isSending) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        horizontal = AppSpacing.screenHorizontal,
                        vertical = AppSpacing.md
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            modifier = Modifier.padding(top = AppSpacing.sm, bottom = AppSpacing.sm)
                        ) {
                            CompanionCharacter(mood = CompanionMood.WELCOMING, size = 104.dp)
                            Text(
                                text = "Talk through your next reflection",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Messages go straight to your Future You coaching backend using your real recordings and goals. No canned replies.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    items(quickPrompts) { prompt ->
                        AnimatedCard(
                            onClick = { viewModel.sendMessage(prompt) },
                            shape = AppShapes.OptionRow
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        horizontal = AppSpacing.screenHorizontal,
                        vertical = AppSpacing.sm
                    ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubbleRow(
                            message = msg,
                            timestamp = timeFormat.format(Date(msg.timestampMs)),
                            onCopy = { clipboard.setText(AnnotatedString(msg.content)) }
                        )
                    }
                    if (isSending) {
                        item(key = "thinking") {
                            ThinkingBubble()
                        }
                    }
                }
            }

            // Input bar
            Surface(
                shape = AppShapes.FloatingNav,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.sm)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Ask your speaking coach...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.mutedText
                            )
                        },
                        maxLines = 4,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    val canSend = inputText.isNotBlank() && !isSending
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) MaterialTheme.colorScheme.primary else palette.disabledBg
                            )
                            .clickable(enabled = canSend) {
                                val text = inputText
                                inputText = ""
                                viewModel.sendMessage(text)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Send message",
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary else palette.disabledContent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleRow(
    message: CompanionMessageRecord,
    timestamp: String,
    onCopy: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Column(
                modifier = Modifier.widthIn(max = 310.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = AppShapes.ChatBot,
                    color = if (message.isError) palette.destructiveContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (message.isError) palette.destructive.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (message.isError) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = palette.destructive,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Unavailable",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.destructive
                                )
                            }
                        }
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    Text(
                        text = timestamp,
                        style = NumericTextStyles.Caption,
                        color = palette.mutedText
                    )
                    if (!message.isError) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy response",
                            tint = palette.mutedText,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable(onClick = onCopy)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.widthIn(max = 290.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = AppShapes.ChatUser,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
                Text(
                    text = timestamp,
                    style = NumericTextStyles.Caption,
                    color = palette.mutedText,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    val palette = FutureYouThemeTokens.colors
    val animationsEnabled = rememberAnimationsEnabled()
    val transition = rememberInfiniteTransition(label = "dots")
    val phase by if (animationsEnabled) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dot_phase"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    Surface(
        shape = AppShapes.ChatBot,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { i ->
                val active = (phase - i).let { d -> d in 0f..1f || d in -3f..-2f }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(if (active) 1f else 0.35f)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Thinking",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
        }
    }
}
