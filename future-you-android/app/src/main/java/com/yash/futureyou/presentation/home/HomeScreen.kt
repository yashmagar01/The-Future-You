package com.yash.futureyou.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yash.futureyou.domain.model.SyncStatus
import com.yash.futureyou.presentation.theme.PrimaryButton
import com.yash.futureyou.presentation.theme.Spacing
import com.yash.futureyou.presentation.theme.StandardCard
import com.yash.futureyou.presentation.theme.dataTextStyles
import com.yash.futureyou.presentation.viewmodel.HomeViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeScreen(
    onRecordClick: () -> Unit,
    onRecordingClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val totalRecordings by viewModel.totalRecordings.collectAsStateWithLifecycle()
    val totalDuration by viewModel.totalDuration.collectAsStateWithLifecycle()
    val dateFormat = SimpleDateFormat("MMM d", Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "The Future You",
                    style = MaterialTheme.typography.displaySmall
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = profile?.displayName?.takeIf { it.isNotBlank() }?.let { "Welcome back, $it" }
                        ?: "Ready for your next reflection?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onProfileClick) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "Profile",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        StandardCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.md),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatColumn(label = "Recordings", value = totalRecordings.toString())
                StatColumn(label = "Total Time", value = viewModel.formatDuration(totalDuration))
                StatColumn(label = "Streak", value = "${profile?.currentStreak ?: 0} days")
            }
        }

        PrimaryButton(onClick = onRecordClick) {
            Text("Record New Reflection", style = MaterialTheme.typography.labelLarge)
        }

        Text("Recent Recordings", style = MaterialTheme.typography.headlineSmall)

        if (recordings.isEmpty()) {
            StandardCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No recordings yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = "Start your first reflection to see it here",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                items(recordings, key = { it.id }) { recording ->
                    RecordingCard(
                        title = if (recording.prompt.length > 40) recording.prompt.take(40) + "..." else recording.prompt,
                        date = dateFormat.format(recording.createdAt),
                        duration = formatDuration(recording.durationSeconds.toLong()),
                        score = recording.overallScore,
                        syncStatus = recording.syncStatus,
                        onClick = { onRecordingClick(recording.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun RecordingCard(
    title: String,
    date: String,
    duration: String,
    score: Int?,
    syncStatus: String,
    onClick: () -> Unit
) {
    StandardCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = duration, style = MaterialTheme.dataTextStyles.TabularBody)
                Spacer(Modifier.height(Spacing.xs))
                val statusLabel = when {
                    score != null && score > 0 -> "$score"
                    syncStatus == SyncStatus.UPLOADING -> "Uploading"
                    syncStatus == SyncStatus.UPLOADED -> "Queued"
                    syncStatus == SyncStatus.PROCESSING -> "Analyzing"
                    syncStatus == SyncStatus.AUTH_REQUIRED -> "Sign in"
                    syncStatus == SyncStatus.UPLOAD_FAILED || syncStatus == SyncStatus.FAILED -> "Retry"
                    syncStatus == SyncStatus.COMPLETED -> "—"
                    else -> "Local"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.dataTextStyles.TabularHeadline,
                    color = if (syncStatus in setOf(SyncStatus.FAILED, SyncStatus.UPLOAD_FAILED, SyncStatus.AUTH_REQUIRED)) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }
}

@Composable
fun RowScope.StatColumn(label: String, value: String) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.dataTextStyles.TabularHeadline,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m"
        else -> "${secs}s"
    }
}
