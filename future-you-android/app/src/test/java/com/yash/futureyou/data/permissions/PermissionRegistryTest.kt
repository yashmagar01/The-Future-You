package com.yash.futureyou.data.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionRegistryTest {

    @Test
    fun registryDoesNotIncludeReadMediaVideo() {
        val permissions = PermissionRegistry.SPECS.map { it.manifestPermission }
        assertFalse(permissions.contains("android.permission.READ_MEDIA_VIDEO"))
        assertTrue(permissions.contains("android.permission.CAMERA"))
        assertTrue(permissions.contains("android.permission.RECORD_AUDIO"))
        assertTrue(permissions.contains("android.permission.POST_NOTIFICATIONS"))
    }

    @Test
    fun api31ExcludesNotificationsFromApplicableSpecs() {
        val ids = PermissionRegistry.applicableSpecs(sdkInt = 31).map { it.id }
        assertEquals(listOf(AppPermissionId.CAMERA, AppPermissionId.MICROPHONE), ids)
    }

    @Test
    fun api33IncludesNotifications() {
        val ids = PermissionRegistry.applicableSpecs(sdkInt = 33).map { it.id }
        assertEquals(
            listOf(AppPermissionId.CAMERA, AppPermissionId.MICROPHONE, AppPermissionId.NOTIFICATIONS),
            ids
        )
    }

    @Test
    fun evaluateStatusDetectsPermanentDenial() {
        assertEquals(
            PermissionGrantStatus.GRANTED,
            PermissionRegistry.evaluateStatus(granted = true, applicable = true, requestedBefore = true, shouldShowRationale = false)
        )
        assertEquals(
            PermissionGrantStatus.DENIED,
            PermissionRegistry.evaluateStatus(granted = false, applicable = true, requestedBefore = false, shouldShowRationale = false)
        )
        assertEquals(
            PermissionGrantStatus.DENIED,
            PermissionRegistry.evaluateStatus(granted = false, applicable = true, requestedBefore = true, shouldShowRationale = true)
        )
        assertEquals(
            PermissionGrantStatus.PERMANENTLY_DENIED,
            PermissionRegistry.evaluateStatus(granted = false, applicable = true, requestedBefore = true, shouldShowRationale = false)
        )
        assertEquals(
            PermissionGrantStatus.NOT_REQUIRED,
            PermissionRegistry.evaluateStatus(granted = false, applicable = false, requestedBefore = false, shouldShowRationale = false)
        )
    }

    @Test
    fun needsOnboardingHonorsVersionAndGrantState() {
        val allGranted = PermissionRegistry.buildSnapshot(
            sdkInt = 33,
            grantedMap = mapOf(
                AppPermissionId.CAMERA to true,
                AppPermissionId.MICROPHONE to true,
                AppPermissionId.NOTIFICATIONS to true
            )
        )
        assertFalse(PermissionRegistry.needsOnboarding(allGranted, completedVersion = 0))

        val missingMic = PermissionRegistry.buildSnapshot(
            sdkInt = 33,
            grantedMap = mapOf(
                AppPermissionId.CAMERA to true,
                AppPermissionId.MICROPHONE to false,
                AppPermissionId.NOTIFICATIONS to true
            )
        )
        assertTrue(PermissionRegistry.needsOnboarding(missingMic, completedVersion = 0))
        assertFalse(PermissionRegistry.needsOnboarding(missingMic, completedVersion = PermissionRegistry.CURRENT_PERMISSION_ONBOARDING_VERSION))
    }
}
