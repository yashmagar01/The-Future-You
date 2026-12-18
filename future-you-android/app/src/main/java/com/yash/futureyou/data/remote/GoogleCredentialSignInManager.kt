package com.yash.futureyou.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.yash.futureyou.BuildConfig

sealed class GoogleCredentialOutcome {
    data class Success(
        val idToken: String,
        val rawNonce: String,
        val email: String? = null,
        val displayName: String? = null,
        val avatarUrl: String? = null
    ) : GoogleCredentialOutcome()

    data object Cancelled : GoogleCredentialOutcome()

    data class NotConfigured(val message: String) : GoogleCredentialOutcome()

    data class Failure(val message: String) : GoogleCredentialOutcome()
}

/**
 * Native Google Sign-In powered by AndroidX Credential Manager.
 * Returns a Google ID token paired with the raw nonce required by Supabase Auth.
 */
object GoogleCredentialSignInManager {

    suspend fun requestGoogleIdToken(
        context: Context,
        serverClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID
    ): GoogleCredentialOutcome {
        val trimmedClientId = serverClientId.trim()
        if (trimmedClientId.isBlank()) {
            return GoogleCredentialOutcome.NotConfigured(
                "Google Sign-In needs google.web.client.id (your Google Web OAuth Client ID) configured in local.properties."
            )
        }

        val activity = context.findActivity()
            ?: return GoogleCredentialOutcome.Failure("Unable to open Google account picker without an active screen.")

        val rawNonce = AuthNonce.generateRawNonce()
        val hashedNonce = AuthNonce.sha256Hex(rawNonce)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .setServerClientId(trimmedClientId)
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        return try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleCredentialOutcome.Success(
                    idToken = googleCredential.idToken,
                    rawNonce = rawNonce,
                    email = googleCredential.id.takeIf { it.isNotBlank() },
                    displayName = googleCredential.displayName?.takeIf { it.isNotBlank() },
                    avatarUrl = googleCredential.profilePictureUri?.toString()?.takeIf { it.isNotBlank() }
                )
            } else {
                GoogleCredentialOutcome.Failure("Google returned an unexpected credential type.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleCredentialOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleCredentialOutcome.Failure(
                "No Google account is available on this device, or this app's package/SHA-1 is not registered in Google Cloud OAuth."
            )
        } catch (_: GoogleIdTokenParsingException) {
            GoogleCredentialOutcome.Failure("Unable to parse the Google ID token.")
        } catch (e: GetCredentialException) {
            val msg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.message?.takeIf { it.isNotBlank() }
                ?: "Google sign-in failed. Check your network connection and OAuth configuration."
            GoogleCredentialOutcome.Failure(msg)
        } catch (e: Exception) {
            GoogleCredentialOutcome.Failure(
                e.message?.takeIf { it.isNotBlank() } ?: "Google sign-in failed unexpectedly."
            )
        }
    }

    suspend fun clearCredentialState(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
