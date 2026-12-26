package com.yash.futureyou.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.domain.model.SyncStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight preference hook so Wave 2 can wire `AppPreferences` without creating
 * a cross-agent dependency on `AppPreferences.kt`.
 */
interface NotificationPreferenceReader {
    suspend fun isAnalysisReadyEnabled(): Boolean = true
    suspend fun isFailureAlertsEnabled(): Boolean = true
    suspend fun isUploadStatusEnabled(): Boolean = false
}

object DefaultNotificationPreferenceReader : NotificationPreferenceReader

interface ReflectionNotifier {
    suspend fun notifyEvent(
        recording: Recording,
        eventType: String,
        title: String,
        body: String,
        markNotified: suspend (recordingId: String, eventType: String, notifiedAtMs: Long) -> Boolean
    ): Boolean
}

@Singleton
class ReflectionNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) : ReflectionNotifier {

    @Volatile
    private var preferenceReader: NotificationPreferenceReader = DefaultNotificationPreferenceReader

    fun setPreferenceReader(reader: NotificationPreferenceReader) {
        preferenceReader = reader
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val readyChannel = NotificationChannel(
            CHANNEL_ANALYSIS_READY,
            "Analysis Ready",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when your reflection coaching analysis is ready."
        }

        val statusChannel = NotificationChannel(
            CHANNEL_STATUS_UPDATES,
            "Upload Status",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Optional background upload progress and confirmation updates."
        }

        val actionChannel = NotificationChannel(
            CHANNEL_ACTION_REQUIRED,
            "Action Required",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when an upload needs sign-in or fails permanently."
        }

        manager.createNotificationChannels(listOf(readyChannel, statusChannel, actionChannel))
    }

    override suspend fun notifyEvent(
        recording: Recording,
        eventType: String,
        title: String,
        body: String,
        markNotified: suspend (recordingId: String, eventType: String, notifiedAtMs: Long) -> Boolean
    ): Boolean {
        if (!isEventEligibleForRecording(recording, eventType)) {
            return false
        }
        if (!isPreferenceAllowed(eventType, preferenceReader)) {
            return false
        }
        if (!hasNotificationPermission()) {
            return false
        }

        val nowMs = System.currentTimeMillis()
        val claimed = markNotified(recording.id, eventType, nowMs)
        if (!claimed) {
            return false
        }

        ensureChannels()

        val channelId = channelIdForEvent(eventType)
        val iconRes = iconResForEvent(eventType)
        val pendingIntent = buildDeepLinkPendingIntent(recording.id)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priorityForEvent(eventType))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setCategory(
                if (channelId == CHANNEL_ACTION_REQUIRED) {
                    NotificationCompat.CATEGORY_ERROR
                } else {
                    NotificationCompat.CATEGORY_STATUS
                }
            )
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationIdFor(recording.id), notification)
            true
        }.getOrDefault(false)
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun buildDeepLinkPendingIntent(recordingId: String): PendingIntent {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("futureyou://analysis/$recordingId")
        ).apply {
            setClassName(context.packageName, MAIN_ACTIVITY_CLASS)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_RECORDING_ID, recordingId)
        }
        return PendingIntent.getActivity(
            context,
            recordingId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun iconResForEvent(eventType: String): Int = when (eventType) {
        EVENT_RESULTS_READY -> android.R.drawable.stat_notify_chat
        EVENT_UPLOAD_COMPLETED -> android.R.drawable.stat_sys_upload_done
        else -> android.R.drawable.stat_notify_error
    }

    private fun priorityForEvent(eventType: String): Int = when (eventType) {
        EVENT_UPLOAD_COMPLETED -> NotificationCompat.PRIORITY_DEFAULT
        else -> NotificationCompat.PRIORITY_HIGH
    }

    companion object {
        const val CHANNEL_ANALYSIS_READY = "reflection_analysis_ready"
        const val CHANNEL_STATUS_UPDATES = "reflection_status_updates"
        const val CHANNEL_ACTION_REQUIRED = "reflection_action_required"

        const val EVENT_UPLOAD_COMPLETED = "UPLOAD_COMPLETED"
        const val EVENT_RESULTS_READY = "RESULTS_READY"
        const val EVENT_ANALYSIS_FAILED = "ANALYSIS_FAILED"
        const val EVENT_PERMANENT_FAILURE = "PERMANENT_FAILURE"
        const val EVENT_AUTH_REQUIRED = "AUTH_REQUIRED"

        const val EXTRA_RECORDING_ID = "recording_id"
        private const val MAIN_ACTIVITY_CLASS = "com.yash.futureyou.presentation.MainActivity"

        fun notificationIdFor(recordingId: String): Int =
            ("reflection_$recordingId").hashCode() and 0x7FFFFFFF

        fun channelIdForEvent(eventType: String): String = when (eventType) {
            EVENT_RESULTS_READY -> CHANNEL_ANALYSIS_READY
            EVENT_UPLOAD_COMPLETED -> CHANNEL_STATUS_UPDATES
            else -> CHANNEL_ACTION_REQUIRED
        }

        /** Never notifies RESULTS_READY unless recording is confirmed COMPLETED, and never duplicates same event. */
        fun isEventEligibleForRecording(recording: Recording, eventType: String): Boolean {
            if (recording.lastNotifiedEvent == eventType) return false
            if (eventType == EVENT_RESULTS_READY && recording.syncStatus != SyncStatus.COMPLETED) {
                return false
            }
            return true
        }

        suspend fun isPreferenceAllowed(
            eventType: String,
            reader: NotificationPreferenceReader
        ): Boolean = when (eventType) {
            EVENT_RESULTS_READY -> reader.isAnalysisReadyEnabled()
            EVENT_UPLOAD_COMPLETED -> reader.isUploadStatusEnabled()
            EVENT_ANALYSIS_FAILED, EVENT_PERMANENT_FAILURE, EVENT_AUTH_REQUIRED ->
                reader.isFailureAlertsEnabled()
            else -> false
        }
    }
}
