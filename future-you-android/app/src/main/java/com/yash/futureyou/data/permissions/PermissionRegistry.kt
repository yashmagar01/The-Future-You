package com.yash.futureyou.data.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AppPermissionId {
    CAMERA,
    MICROPHONE,
    NOTIFICATIONS
}

enum class PermissionGrantStatus {
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED,
    NOT_REQUIRED
}

data class AppPermissionSpec(
    val id: AppPermissionId,
    val manifestPermission: String,
    val title: String,
    val rationale: String,
    val featureScope: String,
    val minSdk: Int = 24,
    val isOptional: Boolean = false
)

data class PermissionItemState(
    val spec: AppPermissionSpec,
    val status: PermissionGrantStatus
)

data class PermissionSnapshot(
    val items: List<PermissionItemState>,
    val camera: PermissionGrantStatus,
    val microphone: PermissionGrantStatus,
    val notifications: PermissionGrantStatus,
    val allCaptureGranted: Boolean,
    val hasPermanentDenial: Boolean
)

/**
 * Single authoritative runtime permission registry for The Future You Android app.
 * Note: Video import uses Android Photo Picker (PickVisualMedia), so READ_MEDIA_VIDEO
 * is intentionally not registered or requested.
 */
object PermissionRegistry {
    const val CURRENT_PERMISSION_ONBOARDING_VERSION = 1

    val SPECS: List<AppPermissionSpec> = listOf(
        AppPermissionSpec(
            id = AppPermissionId.CAMERA,
            manifestPermission = Manifest.permission.CAMERA,
            title = "Camera",
            rationale = "Record video reflections and get posture, framing, and presence feedback.",
            featureScope = "Video Reflections & Play posture drills",
            minSdk = 24,
            isOptional = false
        ),
        AppPermissionSpec(
            id = AppPermissionId.MICROPHONE,
            manifestPermission = Manifest.permission.RECORD_AUDIO,
            title = "Microphone",
            rationale = "Capture clear speech for transcription, pacing, filler detection, and coaching.",
            featureScope = "Video Reflections & voice coaching",
            minSdk = 24,
            isOptional = false
        ),
        AppPermissionSpec(
            id = AppPermissionId.NOTIFICATIONS,
            manifestPermission = Manifest.permission.POST_NOTIFICATIONS,
            title = "Notifications",
            rationale = "Get a gentle alert when background analysis finishes or needs your attention.",
            featureScope = "Analysis-ready alerts",
            minSdk = 33,
            isOptional = true
        )
    )

    fun applicableSpecs(sdkInt: Int = Build.VERSION.SDK_INT): List<AppPermissionSpec> =
        SPECS.filter { sdkInt >= it.minSdk }

    fun capturePermissions(): Array<String> = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO
    )

    fun specFor(id: AppPermissionId): AppPermissionSpec =
        SPECS.first { it.id == id }

    fun isGranted(context: Context, id: AppPermissionId): Boolean {
        val spec = specFor(id)
        if (Build.VERSION.SDK_INT < spec.minSdk) return true
        return ContextCompat.checkSelfPermission(context, spec.manifestPermission) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Pure JVM status evaluator (unit-testable without Robolectric). */
    fun evaluateStatus(
        granted: Boolean,
        applicable: Boolean,
        requestedBefore: Boolean,
        shouldShowRationale: Boolean
    ): PermissionGrantStatus = when {
        !applicable -> PermissionGrantStatus.NOT_REQUIRED
        granted -> PermissionGrantStatus.GRANTED
        requestedBefore && !shouldShowRationale -> PermissionGrantStatus.PERMANENTLY_DENIED
        else -> PermissionGrantStatus.DENIED
    }

    /** Pure JVM snapshot builder. */
    fun buildSnapshot(
        sdkInt: Int,
        grantedMap: Map<AppPermissionId, Boolean>,
        requestedBeforeMap: Map<AppPermissionId, Boolean> = emptyMap(),
        shouldShowRationaleMap: Map<AppPermissionId, Boolean> = emptyMap()
    ): PermissionSnapshot {
        val items = SPECS.map { spec ->
            val applicable = sdkInt >= spec.minSdk
            val status = evaluateStatus(
                granted = grantedMap[spec.id] == true,
                applicable = applicable,
                requestedBefore = requestedBeforeMap[spec.id] == true,
                shouldShowRationale = shouldShowRationaleMap[spec.id] == true
            )
            PermissionItemState(spec = spec, status = status)
        }
        val byId = items.associate { it.spec.id to it.status }
        val camera = byId[AppPermissionId.CAMERA] ?: PermissionGrantStatus.DENIED
        val mic = byId[AppPermissionId.MICROPHONE] ?: PermissionGrantStatus.DENIED
        val notifs = byId[AppPermissionId.NOTIFICATIONS] ?: PermissionGrantStatus.NOT_REQUIRED
        return PermissionSnapshot(
            items = items.filter { it.status != PermissionGrantStatus.NOT_REQUIRED },
            camera = camera,
            microphone = mic,
            notifications = notifs,
            allCaptureGranted = camera == PermissionGrantStatus.GRANTED &&
                mic == PermissionGrantStatus.GRANTED,
            hasPermanentDenial = items.any { it.status == PermissionGrantStatus.PERMANENTLY_DENIED }
        )
    }

    fun needsOnboarding(
        snapshot: PermissionSnapshot,
        completedVersion: Int,
        currentVersion: Int = CURRENT_PERMISSION_ONBOARDING_VERSION
    ): Boolean {
        if (completedVersion >= currentVersion) return false
        return snapshot.items.any { it.status != PermissionGrantStatus.GRANTED }
    }

    fun openAppSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}

@Singleton
class AppPermissionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _snapshot = MutableStateFlow(currentSnapshot())
    val snapshot: StateFlow<PermissionSnapshot> = _snapshot.asStateFlow()

    fun isGranted(id: AppPermissionId): Boolean = PermissionRegistry.isGranted(context, id)

    fun currentSnapshot(
        activity: Activity? = null,
        requestedBefore: Set<AppPermissionId> = emptySet()
    ): PermissionSnapshot {
        val sdkInt = Build.VERSION.SDK_INT
        val grantedMap = AppPermissionId.entries.associateWith { id ->
            PermissionRegistry.isGranted(context, id)
        }
        val requestedMap = AppPermissionId.entries.associateWith { id ->
            id in requestedBefore
        }
        val rationaleMap = AppPermissionId.entries.associateWith { id ->
            val spec = PermissionRegistry.specFor(id)
            activity != null &&
                sdkInt >= spec.minSdk &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, spec.manifestPermission)
        }
        return PermissionRegistry.buildSnapshot(
            sdkInt = sdkInt,
            grantedMap = grantedMap,
            requestedBeforeMap = requestedMap,
            shouldShowRationaleMap = rationaleMap
        )
    }

    fun refresh(
        activity: Activity? = null,
        requestedBefore: Set<AppPermissionId> = emptySet()
    ): PermissionSnapshot {
        val updated = currentSnapshot(activity = activity, requestedBefore = requestedBefore)
        _snapshot.value = updated
        return updated
    }

    fun openAppSettingsIntent(): Intent = PermissionRegistry.openAppSettingsIntent(context)
}
