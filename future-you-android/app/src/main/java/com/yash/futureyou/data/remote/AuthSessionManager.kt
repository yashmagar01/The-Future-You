package com.yash.futureyou.data.remote

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.annotations.SerializedName
import com.yash.futureyou.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import javax.inject.Inject
import javax.inject.Singleton

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "future_you_auth")

enum class EndpointMode {
    DEFAULT,
    EMULATOR,
    PHYSICAL_DEVICE
}

data class AuthSessionState(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtEpochMs: Long = 0L,
    val email: String? = null,
    val userId: String? = null,
    val sessionExpired: Boolean = false
) {
    val isSignedIn: Boolean get() = !accessToken.isNullOrBlank() && !sessionExpired
}

class AuthExpiredException(message: String) : Exception(message)

data class PasswordSignInRequest(
    val email: String,
    val password: String
)

data class RefreshTokenRequest(
    @SerializedName("refresh_token")
    val refreshToken: String
)

data class SupabaseAuthUser(
    val id: String? = null,
    val email: String? = null
)

data class SupabaseTokenResponse(
    @SerializedName("access_token")
    val accessToken: String? = null,
    @SerializedName("refresh_token")
    val refreshToken: String? = null,
    @SerializedName("expires_in")
    val expiresIn: Long? = null,
    val user: SupabaseAuthUser? = null,
    val error: String? = null,
    @SerializedName("error_description")
    val errorDescription: String? = null,
    val msg: String? = null
)

interface SupabaseAuthApi {
    @POST
    suspend fun requestToken(
        @Url url: String,
        @Header("apikey") anonKey: String,
        @Query("grant_type") grantType: String,
        @Body body: Any
    ): Response<SupabaseTokenResponse>
}

interface AuthSessionProvider {
    val sessionState: Flow<AuthSessionState>
    val endpointMode: Flow<EndpointMode>
    suspend fun getValidAccessToken(forceRefresh: Boolean = false): String
    suspend fun signIn(email: String, password: String): Result<AuthSessionState>
    suspend fun signOut()
    suspend fun setEndpointMode(mode: EndpointMode)
    fun getActiveBaseUrl(): String
}

@Singleton
class DataStoreAuthSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authApi: SupabaseAuthApi
) : AuthSessionProvider {

    private val refreshMutex = Mutex()

    @Volatile
    private var cachedEndpointMode: EndpointMode = EndpointMode.DEFAULT

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT = longPreferencesKey("expires_at_epoch_ms")
        val EMAIL = stringPreferencesKey("user_email")
        val USER_ID = stringPreferencesKey("user_id")
        val SESSION_EXPIRED = booleanPreferencesKey("session_expired")
        val ENDPOINT_MODE = stringPreferencesKey("endpoint_mode")
    }

    override val sessionState: Flow<AuthSessionState> = context.authDataStore.data.map { prefs ->
        AuthSessionState(
            accessToken = prefs[Keys.ACCESS_TOKEN],
            refreshToken = prefs[Keys.REFRESH_TOKEN],
            expiresAtEpochMs = prefs[Keys.EXPIRES_AT] ?: 0L,
            email = prefs[Keys.EMAIL],
            userId = prefs[Keys.USER_ID],
            sessionExpired = prefs[Keys.SESSION_EXPIRED] ?: false
        )
    }

    override val endpointMode: Flow<EndpointMode> = context.authDataStore.data.map { prefs ->
        val mode = runCatching {
            EndpointMode.valueOf(prefs[Keys.ENDPOINT_MODE] ?: EndpointMode.DEFAULT.name)
        }.getOrDefault(EndpointMode.DEFAULT)
        cachedEndpointMode = mode
        mode
    }

    override fun getActiveBaseUrl(): String {
        if (!BuildConfig.DEBUG) {
            return BuildConfig.API_BASE_URL
        }
        return when (cachedEndpointMode) {
            EndpointMode.DEFAULT -> BuildConfig.API_BASE_URL
            EndpointMode.EMULATOR -> BuildConfig.EMULATOR_API_BASE_URL
            EndpointMode.PHYSICAL_DEVICE -> BuildConfig.DEVICE_API_BASE_URL
        }
    }

    override suspend fun setEndpointMode(mode: EndpointMode) {
        val safeMode = if (BuildConfig.DEBUG) mode else EndpointMode.DEFAULT
        cachedEndpointMode = safeMode
        context.authDataStore.edit { prefs ->
            prefs[Keys.ENDPOINT_MODE] = safeMode.name
        }
    }

    override suspend fun getValidAccessToken(forceRefresh: Boolean): String = refreshMutex.withLock {
        val current = sessionState.first()
        val now = System.currentTimeMillis()
        val token = current.accessToken
        if (!forceRefresh && !current.sessionExpired && !token.isNullOrBlank() && current.expiresAtEpochMs > now + 30_000L) {
            return token
        }

        val refreshToken = current.refreshToken
        if (refreshToken.isNullOrBlank()) {
            markSessionExpired()
            throw AuthExpiredException("Please sign in to upload and analyze recordings.")
        }

        val supabaseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
        val anonKey = BuildConfig.SUPABASE_ANON_KEY
        if (supabaseUrl.isBlank() || anonKey.isBlank()) {
            if (!forceRefresh && !token.isNullOrBlank() && !current.sessionExpired) {
                return token
            }
            markSessionExpired()
            throw AuthExpiredException("Supabase client config missing; please sign in again.")
        }

        return try {
            val response = authApi.requestToken(
                url = "$supabaseUrl/auth/v1/token",
                anonKey = anonKey,
                grantType = "refresh_token",
                body = RefreshTokenRequest(refreshToken)
            )
            val body = response.body()
            if (response.isSuccessful && body != null && !body.accessToken.isNullOrBlank()) {
                val nextExpiresAt = now + ((body.expiresIn ?: 3600L) * 1000L)
                saveSession(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken ?: refreshToken,
                    expiresAtEpochMs = nextExpiresAt,
                    email = body.user?.email ?: current.email,
                    userId = body.user?.id ?: current.userId
                )
                body.accessToken
            } else {
                markSessionExpired()
                val msg = body?.errorDescription ?: body?.msg ?: "Session expired. Please sign in again."
                throw AuthExpiredException(msg)
            }
        } catch (e: AuthExpiredException) {
            throw e
        } catch (e: Exception) {
            if (!forceRefresh && !token.isNullOrBlank() && current.expiresAtEpochMs > now) {
                token
            } else {
                throw e
            }
        }
    }

    override suspend fun signIn(email: String, password: String): Result<AuthSessionState> {
        val supabaseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
        val anonKey = BuildConfig.SUPABASE_ANON_KEY
        if (supabaseUrl.isBlank() || anonKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Configure supabase.url and supabase.anon.key in local.properties to sign in.")
            )
        }
        return runCatching {
            val response = authApi.requestToken(
                url = "$supabaseUrl/auth/v1/token",
                anonKey = anonKey,
                grantType = "password",
                body = PasswordSignInRequest(email.trim(), password)
            )
            val body = response.body()
            if (!response.isSuccessful || body == null || body.accessToken.isNullOrBlank()) {
                val detail = body?.errorDescription ?: body?.msg ?: body?.error ?: "Invalid email or password (${response.code()})"
                throw IllegalStateException(detail)
            }
            val now = System.currentTimeMillis()
            val expiresAt = now + ((body.expiresIn ?: 3600L) * 1000L)
            saveSession(
                accessToken = body.accessToken,
                refreshToken = body.refreshToken.orEmpty(),
                expiresAtEpochMs = expiresAt,
                email = body.user?.email ?: email.trim(),
                userId = body.user?.id
            )
        }
    }

    override suspend fun signOut() {
        context.authDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EXPIRES_AT)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.USER_ID)
            prefs[Keys.SESSION_EXPIRED] = false
        }
    }

    private suspend fun saveSession(
        accessToken: String,
        refreshToken: String,
        expiresAtEpochMs: Long,
        email: String?,
        userId: String?
    ): AuthSessionState {
        val next = AuthSessionState(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochMs = expiresAtEpochMs,
            email = email,
            userId = userId,
            sessionExpired = false
        )
        context.authDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
            prefs[Keys.EXPIRES_AT] = expiresAtEpochMs
            if (email != null) prefs[Keys.EMAIL] = email
            if (userId != null) prefs[Keys.USER_ID] = userId
            prefs[Keys.SESSION_EXPIRED] = false
        }
        return next
    }

    private suspend fun markSessionExpired() {
        context.authDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs[Keys.SESSION_EXPIRED] = true
        }
    }
}
