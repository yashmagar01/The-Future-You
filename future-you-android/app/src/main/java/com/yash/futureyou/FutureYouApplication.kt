package com.yash.futureyou

import android.app.Application
import com.yash.futureyou.data.notifications.NotificationPreferenceReader
import com.yash.futureyou.data.notifications.ReflectionNotificationManager
import com.yash.futureyou.data.preferences.AppPreferences
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import com.yash.futureyou.data.storage.MediaExportManager
import com.yash.futureyou.domain.model.Recording
import com.yash.futureyou.presentation.components.CompanionRiveRuntime
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FutureYouApplication : Application() {

    @Inject
    lateinit var recordingSyncRepository: RecordingSyncRepository

    @Inject
    lateinit var reflectionNotificationManager: ReflectionNotificationManager

    @Inject
    lateinit var appPreferences: AppPreferences

    @Inject
    lateinit var mediaExportManager: MediaExportManager

    @Inject
    lateinit var authSessionProvider: AuthSessionProvider

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var notifPrefsSnapshot = NotificationPrefsSnapshot()

    private data class NotificationPrefsSnapshot(
        val masterEnabled: Boolean = true,
        val analysisReady: Boolean = true,
        val failures: Boolean = true,
        val uploadStatus: Boolean = false
    )

    override fun onCreate() {
        super.onCreate()
        // Idempotent and non-throwing: enables Rive Logcat logging only in debug builds and loads
        // the native runtime once before any Noor composable renders. Failure keeps Canvas Noor.
        CompanionRiveRuntime.initialize(
            context = applicationContext,
            enableDebugLogging = BuildConfig.DEBUG
        )
        SharedContentCatalog.initialize(this)

        reflectionNotificationManager.setPreferenceReader(object : NotificationPreferenceReader {
            override suspend fun isAnalysisReadyEnabled(): Boolean {
                val snapshot = readLatestSnapshot()
                return snapshot.masterEnabled && snapshot.analysisReady
            }

            override suspend fun isFailureAlertsEnabled(): Boolean {
                val snapshot = readLatestSnapshot()
                return snapshot.masterEnabled && snapshot.failures
            }

            override suspend fun isUploadStatusEnabled(): Boolean {
                val snapshot = readLatestSnapshot()
                return snapshot.masterEnabled && snapshot.uploadStatus
            }
        })

        runCatching {
            reflectionNotificationManager.ensureChannels()
        }

        applicationScope.launch {
            runCatching {
                combine(
                    appPreferences.notificationsEnabled,
                    appPreferences.notifyAnalysisReady,
                    appPreferences.notifyFailures,
                    appPreferences.notifyUploadStatus
                ) { master, ready, failures, uploadStatus ->
                    NotificationPrefsSnapshot(
                        masterEnabled = master,
                        analysisReady = ready,
                        failures = failures,
                        uploadStatus = uploadStatus
                    )
                }.collect { snapshot ->
                    notifPrefsSnapshot = snapshot
                }
            }
        }

        applicationScope.launch {
            runCatching { recordingSyncRepository.recoverStaleStates() }
            val currentScope = runCatching {
                authSessionProvider.sessionState.first().userId
                    ?.takeIf { it.isNotBlank() }
                    ?: Recording.LOCAL_SCOPE
            }.getOrDefault(Recording.LOCAL_SCOPE)
            if (currentScope != Recording.LOCAL_SCOPE) {
                runCatching { recordingSyncRepository.retryPendingRecordings(userScope = currentScope) }
            }
            runCatching { mediaExportManager.recoverAndRetryPendingExports(currentScope) }
        }
    }

    private suspend fun readLatestSnapshot(): NotificationPrefsSnapshot =
        runCatching {
            NotificationPrefsSnapshot(
                masterEnabled = appPreferences.notificationsEnabled.first(),
                analysisReady = appPreferences.notifyAnalysisReady.first(),
                failures = appPreferences.notifyFailures.first(),
                uploadStatus = appPreferences.notifyUploadStatus.first()
            ).also { notifPrefsSnapshot = it }
        }.getOrDefault(notifPrefsSnapshot)
}
