package com.yash.futureyou

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.yash.futureyou.data.remote.AuthExpiredException
import com.yash.futureyou.data.remote.AuthTokenCipher
import com.yash.futureyou.data.remote.DataStoreAuthSessionManager
import com.yash.futureyou.data.remote.EndpointMode
import com.yash.futureyou.data.remote.GoogleIdTokenSignInRequest
import com.yash.futureyou.data.remote.SupabaseAuthApi
import com.yash.futureyou.data.remote.SupabaseAuthUser
import com.yash.futureyou.data.remote.SupabaseTokenResponse
import com.yash.futureyou.data.remote.SupabaseUserMetadata
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private class JvmAesGcmTokenCipher(
    var failEncrypt: Boolean = false
) : AuthTokenCipher {
    private val key = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")
    private val rng = SecureRandom()

    override fun encrypt(plaintext: String): String? {
        if (failEncrypt) return null
        return runCatching {
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = iv + encrypted
            AuthTokenCipher.ENC_PREFIX + Base64.getEncoder().encodeToString(combined)
        }.getOrNull()
    }

    override fun decrypt(ciphertext: String): String? {
        if (!AuthTokenCipher.isEncrypted(ciphertext)) return null
        return runCatching {
            val combined = Base64.getDecoder().decode(ciphertext.removePrefix(AuthTokenCipher.ENC_PREFIX))
            if (combined.size <= 12) return null
            val iv = combined.copyOfRange(0, 12)
            val encrypted = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }
}

private class StubSupabaseAuthApi : SupabaseAuthApi {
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

@OptIn(ExperimentalCoroutinesApi::class)
class AuthSessionManagerTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun setUpMainDispatcher() {
            Dispatchers.setMain(UnconfinedTestDispatcher())
        }

        @JvmStatic
        @AfterClass
        fun tearDownMainDispatcher() {
            Dispatchers.resetMain()
        }
    }

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val accessKey = stringPreferencesKey("access_token")
    private val refreshKey = stringPreferencesKey("refresh_token")
    private val expiresKey = longPreferencesKey("expires_at_epoch_ms")
    private val expiredFlagKey = booleanPreferencesKey("session_expired")

    @Test
    fun migratesLegacyPlaintextTokensToEncryptedWithoutBreakingValidSession() = runTest {
        val file = File(tempFolder.newFolder(), "auth_migrate.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        dataStore.edit { prefs ->
            prefs[accessKey] = "legacy-plain-jwt"
            prefs[refreshKey] = "legacy-plain-refresh"
            prefs[expiresKey] = System.currentTimeMillis() + 3_600_000L
            prefs[expiredFlagKey] = false
        }

        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = StubSupabaseAuthApi(),
            tokenCipher = JvmAesGcmTokenCipher(),
            ioDispatcher = Dispatchers.IO
        )

        val validToken = manager.getValidAccessToken()
        assertEquals("legacy-plain-jwt", validToken)

        val rawPrefs = dataStore.data.first()
        val storedAccess = rawPrefs[accessKey]
        val storedRefresh = rawPrefs[refreshKey]
        assertTrue(AuthTokenCipher.isEncrypted(storedAccess))
        assertTrue(AuthTokenCipher.isEncrypted(storedRefresh))
        assertTrue(storedAccess != "legacy-plain-jwt")
        assertTrue(storedRefresh != "legacy-plain-refresh")

        val state = manager.sessionState.first()
        assertTrue(state.isSignedIn)
        assertEquals("legacy-plain-jwt", state.accessToken)
    }

    @Test
    fun preservesValidSessionWhenMigrationEncryptionFails() = runTest {
        val file = File(tempFolder.newFolder(), "auth_mig_fail.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        dataStore.edit { prefs ->
            prefs[accessKey] = "legacy-jwt-keep"
            prefs[refreshKey] = "legacy-refresh-keep"
            prefs[expiresKey] = System.currentTimeMillis() + 3_600_000L
            prefs[expiredFlagKey] = false
        }

        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = StubSupabaseAuthApi(),
            tokenCipher = JvmAesGcmTokenCipher(failEncrypt = true),
            ioDispatcher = Dispatchers.IO
        )

        assertEquals("legacy-jwt-keep", manager.getValidAccessToken())
        val rawPrefs = dataStore.data.first()
        assertEquals("legacy-jwt-keep", rawPrefs[accessKey])
        assertTrue(manager.sessionState.first().isSignedIn)
    }

    @Test
    fun refusesPlaintextFallbackWhenSavingRefreshedTokensAndEncryptionFails() = runTest {
        val file = File(tempFolder.newFolder(), "auth_save_fail.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val cipher = JvmAesGcmTokenCipher()
        dataStore.edit { prefs ->
            prefs[accessKey] = cipher.encrypt("expired-jwt")!!
            prefs[refreshKey] = cipher.encrypt("valid-refresh")!!
            prefs[expiresKey] = 0L
            prefs[expiredFlagKey] = false
        }

        val refreshApi = object : SupabaseAuthApi {
            override suspend fun requestToken(
                url: String,
                anonKey: String,
                grantType: String,
                body: Any
            ): Response<SupabaseTokenResponse> = Response.success(
                SupabaseTokenResponse(
                    accessToken = "new-plaintext-should-not-persist",
                    refreshToken = "new-refresh-should-not-persist",
                    expiresIn = 3600L
                )
            )

            override suspend fun logout(
                url: String,
                anonKey: String,
                bearerToken: String
            ): Response<Unit> = Response.success(Unit)
        }

        cipher.failEncrypt = true
        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = refreshApi,
            tokenCipher = cipher,
            ioDispatcher = Dispatchers.IO,
            supabaseUrl = "https://test.supabase.co",
            supabaseAnonKey = "test-anon-key"
        )

        var threw = false
        try {
            manager.getValidAccessToken(forceRefresh = true)
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        val rawPrefs = dataStore.data.first()
        assertTrue(AuthTokenCipher.isEncrypted(rawPrefs[accessKey]))
    }

    @Test
    fun clearsCorruptCiphertextAndMarksSessionExpiredWithoutCrashing() = runTest {
        val file = File(tempFolder.newFolder(), "auth_corrupt.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        dataStore.edit { prefs ->
            prefs[accessKey] = "${AuthTokenCipher.ENC_PREFIX}not-valid-base64-or-tag!!!"
            prefs[refreshKey] = "${AuthTokenCipher.ENC_PREFIX}also-corrupt!!!"
            prefs[expiresKey] = System.currentTimeMillis() + 3_600_000L
            prefs[expiredFlagKey] = false
        }

        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = StubSupabaseAuthApi(),
            tokenCipher = JvmAesGcmTokenCipher(),
            ioDispatcher = Dispatchers.IO
        )

        var threwAuthExpired = false
        try {
            manager.getValidAccessToken()
        } catch (_: AuthExpiredException) {
            threwAuthExpired = true
        }
        assertTrue(threwAuthExpired)

        val rawPrefs = dataStore.data.first()
        assertNull(rawPrefs[accessKey])
        assertNull(rawPrefs[refreshKey])
        assertEquals(true, rawPrefs[expiredFlagKey])
        assertFalse(manager.sessionState.first().isSignedIn)
    }

    @Test
    fun loadsPersistedEndpointModeOnColdStartBeforeFlowCollection() = runTest {
        val dir = tempFolder.newFolder()
        val file1 = File(dir, "auth_endpoint_1.preferences_pb")
        val file2 = File(dir, "auth_endpoint_2.preferences_pb")
        val ioJob = SupervisorJob()
        val ioTestScope = CoroutineScope(ioJob + Dispatchers.IO)
        try {
            val dataStore1 = PreferenceDataStoreFactory.create(scope = ioTestScope) { file1 }
            val firstManager = DataStoreAuthSessionManager(
                dataStore = dataStore1,
                authApi = StubSupabaseAuthApi(),
                tokenCipher = JvmAesGcmTokenCipher(),
                ioDispatcher = Dispatchers.IO
            )
            firstManager.setEndpointMode(EndpointMode.PHYSICAL_DEVICE)
            assertEquals(BuildConfig.DEVICE_API_BASE_URL, firstManager.getActiveBaseUrl())

            // Copy persisted DataStore file to a fresh path to simulate cold process restart cleanly in JVM
            file1.copyTo(file2, overwrite = true)
            val dataStore2 = PreferenceDataStoreFactory.create(scope = ioTestScope) { file2 }
            val coldManager = DataStoreAuthSessionManager(
                dataStore = dataStore2,
                authApi = StubSupabaseAuthApi(),
                tokenCipher = JvmAesGcmTokenCipher(),
                ioDispatcher = Dispatchers.IO
            )
            assertEquals(BuildConfig.DEVICE_API_BASE_URL, coldManager.getActiveBaseUrl())
        } finally {
            runBlocking { ioJob.cancelAndJoin() }
        }
    }

    @Test
    fun freshUnsignedInUserDoesNotMarkSessionExpired() = runTest {
        val file = File(tempFolder.newFolder(), "auth_fresh.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = StubSupabaseAuthApi(),
            tokenCipher = JvmAesGcmTokenCipher(),
            ioDispatcher = Dispatchers.IO
        )

        var threw = false
        try {
            manager.getValidAccessToken()
        } catch (_: AuthExpiredException) {
            threw = true
        }
        assertTrue(threw)
        assertFalse(manager.sessionState.first().sessionExpired)
    }

    @Test
    fun googleIdTokenExchangeSendsRawNonceAndPersistsEncryptedSessionWithMetadata() = runTest {
        val file = File(tempFolder.newFolder(), "auth_google.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        var capturedGrantType: String? = null
        var capturedRequest: GoogleIdTokenSignInRequest? = null
        var logoutBearer: String? = null

        val api = object : SupabaseAuthApi {
            override suspend fun requestToken(
                url: String,
                anonKey: String,
                grantType: String,
                body: Any
            ): Response<SupabaseTokenResponse> {
                capturedGrantType = grantType
                capturedRequest = body as GoogleIdTokenSignInRequest
                return Response.success(
                    SupabaseTokenResponse(
                        accessToken = "sb-access-token",
                        refreshToken = "sb-refresh-token",
                        expiresIn = 3600L,
                        user = SupabaseAuthUser(
                            id = "11111111-2222-3333-4444-555555555555",
                            email = "speaker@example.com",
                            userMetadata = SupabaseUserMetadata(
                                fullName = "Yash Speaker",
                                avatarUrl = "https://example.com/avatar.png"
                            )
                        )
                    )
                )
            }

            override suspend fun logout(url: String, anonKey: String, bearerToken: String): Response<Unit> {
                logoutBearer = bearerToken
                return Response.success(Unit)
            }
        }

        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = api,
            tokenCipher = JvmAesGcmTokenCipher(),
            ioDispatcher = Dispatchers.IO,
            supabaseUrl = "https://test.supabase.co",
            supabaseAnonKey = "public-anon-key"
        )

        val result = manager.signInWithGoogleIdToken("google-jwt-123", "raw-nonce-abc")
        assertTrue(result.isSuccess)
        assertEquals("id_token", capturedGrantType)
        assertEquals("google", capturedRequest?.provider)
        assertEquals("google-jwt-123", capturedRequest?.idToken)
        assertEquals("raw-nonce-abc", capturedRequest?.nonce)

        val stored = manager.sessionState.first()
        assertTrue(stored.isSignedIn)
        assertEquals("11111111-2222-3333-4444-555555555555", stored.userId)
        assertEquals("speaker@example.com", stored.email)
        assertEquals("Yash Speaker", stored.displayName)
        assertEquals("sb-access-token", stored.accessToken)
        val rawPrefs = dataStore.data.first()
        assertTrue(AuthTokenCipher.isEncrypted(rawPrefs[accessKey]))
        assertTrue(AuthTokenCipher.isEncrypted(rawPrefs[refreshKey]))

        manager.signOut()
        assertEquals("Bearer sb-access-token", logoutBearer)
        assertFalse(manager.sessionState.first().isSignedIn)
        assertNull(manager.sessionState.first().userId)
    }

    @Test
    fun googleIdTokenExchangeParsesSupabaseErrorBodyOnFailure() = runTest {
        val file = File(tempFolder.newFolder(), "auth_google_err.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }
        val api = object : SupabaseAuthApi {
            override suspend fun requestToken(
                url: String,
                anonKey: String,
                grantType: String,
                body: Any
            ): Response<SupabaseTokenResponse> = Response.error(
                400,
                """{"error":"invalid_grant","error_description":"Nonce mismatch detected"}"""
                    .toResponseBody("application/json".toMediaType())
            )

            override suspend fun logout(url: String, anonKey: String, bearerToken: String): Response<Unit> =
                Response.success(Unit)
        }

        val manager = DataStoreAuthSessionManager(
            dataStore = dataStore,
            authApi = api,
            tokenCipher = JvmAesGcmTokenCipher(),
            ioDispatcher = Dispatchers.IO,
            supabaseUrl = "https://test.supabase.co",
            supabaseAnonKey = "public-anon-key"
        )

        val result = manager.signInWithGoogleIdToken("bad-token", "bad-nonce")
        assertTrue(result.isFailure)
        assertEquals("Nonce mismatch detected", result.exceptionOrNull()?.message)
        assertFalse(manager.sessionState.first().isSignedIn)
    }
}
