package com.yash.futureyou

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.yash.futureyou.data.remote.AndroidKeyStoreTokenCipher
import com.yash.futureyou.data.remote.AudioRecorderManager
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthTokenCipher
import com.yash.futureyou.data.remote.DataStoreAuthSessionManager
import com.yash.futureyou.data.remote.SupabaseAuthApi
import com.yash.futureyou.data.remote.SupabaseTokenResponse
import com.yash.futureyou.data.repository.WorkManagerRecordingSyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.io.File
import java.security.KeyStore
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PhaseARuntimeAcceptanceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val stubAuthApi = object : SupabaseAuthApi {
        override suspend fun requestToken(
            url: String,
            anonKey: String,
            grantType: String,
            body: Any
        ): Response<SupabaseTokenResponse> = Response.success(SupabaseTokenResponse())

        override suspend fun logout(
            url: String,
            anonKey: String,
            bearerToken: String
        ): Response<Unit> = Response.success(Unit)
    }

    @Test
    fun androidKeyStorePersistsKeyMigratesPlaintextAndHandlesInvalidatedKey() = runBlocking {
        val alias = "test_fy_keystore_${UUID.randomUUID()}"
        val cipher1 = AndroidKeyStoreTokenCipher(keyAlias = alias)
        val encrypted = cipher1.encrypt("real-jwt-payload-123")
        assertNotNull(encrypted)
        assertTrue(AuthTokenCipher.isEncrypted(encrypted))

        // New cipher instance on the same alias verifies key persistence in AndroidKeyStore
        val cipher2 = AndroidKeyStoreTokenCipher(keyAlias = alias)
        assertEquals("real-jwt-payload-123", cipher2.decrypt(encrypted!!))

        // Verify legacy plaintext migration on real Android DataStore + AndroidKeyStore
        val dsJob = SupervisorJob()
        val dsScope = CoroutineScope(dsJob + Dispatchers.IO)
        val dsFile = File(context.cacheDir, "ks_test_${UUID.randomUUID()}.preferences_pb")
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = dsScope) { dsFile }
            val accessKey = stringPreferencesKey("access_token")
            val refreshKey = stringPreferencesKey("refresh_token")
            val expiresKey = longPreferencesKey("expires_at_epoch_ms")
            val expiredKey = booleanPreferencesKey("session_expired")

            dataStore.edit { prefs ->
                prefs[accessKey] = "legacy-device-jwt"
                prefs[refreshKey] = "legacy-device-refresh"
                prefs[expiresKey] = System.currentTimeMillis() + 3_600_000L
                prefs[expiredKey] = false
            }

            val manager = DataStoreAuthSessionManager(
                dataStore = dataStore,
                authApi = stubAuthApi,
                tokenCipher = cipher1,
                ioDispatcher = Dispatchers.IO
            )
            assertEquals("legacy-device-jwt", manager.getValidAccessToken())
            val migratedAccess = dataStore.data.first()[accessKey]
            assertTrue(AuthTokenCipher.isEncrypted(migratedAccess))
            assertEquals("legacy-device-jwt", cipher2.decrypt(migratedAccess!!))

            // Simulate key invalidation/deletion in AndroidKeyStore
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            ks.deleteEntry(alias)
            assertNull(cipher2.decrypt(migratedAccess))

            var expiredThrown = false
            try {
                manager.getValidAccessToken()
            } catch (_: AuthExpiredException) {
                expiredThrown = true
            }
            assertTrue(expiredThrown)
            val afterInvalidation = dataStore.data.first()
            assertNull(afterInvalidation[accessKey])
            assertEquals(true, afterInvalidation[expiredKey])
        } finally {
            dsJob.cancel()
            dsFile.delete()
            runCatching {
                KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(alias)
            }
        }
    }

    @Test
    fun workManagerSchedulesUniqueWorkWithConnectedConstraintAndDeduplicates() {
        val workId = "runtime-test-${UUID.randomUUID()}"
        val uniqueName = WorkManagerRecordingSyncScheduler.uniqueWorkName(workId)
        val wm = WorkManager.getInstance(context)
        try {
            val scheduler = WorkManagerRecordingSyncScheduler(context)
            scheduler.scheduleUpload(workId)
            scheduler.scheduleUpload(workId)

            val infos = wm.getWorkInfosForUniqueWork(uniqueName).get()
            assertEquals(1, infos.size)
            val state = infos.first().state
            assertTrue(
                state == WorkInfo.State.ENQUEUED ||
                    state == WorkInfo.State.RUNNING ||
                    state == WorkInfo.State.BLOCKED ||
                    state == WorkInfo.State.SUCCEEDED
            )
        } finally {
            wm.cancelUniqueWork(uniqueName)
        }
    }

    @Test
    fun audioRecorderManagerEnforcesOwnershipAndReleasesOnStopAndCancel() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                android.Manifest.permission.RECORD_AUDIO
            )
        }

        val manager = AudioRecorderManager(context)
        val recordedPath = manager.startRecording("owner-A")
        assertTrue(recordedPath.isNotBlank())
        assertTrue(File(recordedPath).exists())

        manager.pauseRecording("owner-A")
        manager.resumeRecording("owner-A")

        // Competing owner cannot stop or cancel owner-A's active session
        assertEquals("", manager.stopRecording("owner-B"))
        manager.cancelRecording("owner-B")
        assertTrue(File(recordedPath).exists())

        // Owner-A explicit stop returns path and releases recorder
        assertEquals(recordedPath, manager.stopRecording("owner-A"))
        assertTrue(File(recordedPath).exists())
        File(recordedPath).delete()

        // Owner-A explicit cancel deletes captured file and releases recorder
        val secondPath = manager.startRecording("owner-A")
        assertTrue(File(secondPath).exists())
        manager.cancelRecording("owner-A")
        assertFalse(File(secondPath).exists())
    }
}
