package com.example.data.drive

import android.app.Activity
import android.content.Context
import android.content.IntentSender
import androidx.activity.result.IntentSenderRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.security.SecurityPreferences
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Base64
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Handles official Google OAuth 2.0 sign-in and Drive authorization using:
 * - Credential Manager (GetSignInWithGoogleOption) for account identity (Gmail address).
 * - Google Identity Services AuthorizationClient for OAuth access tokens scoped strictly to
 *   Google Drive appDataFolder (drive.appdata) so Glass Vault only sees its own encrypted backups.
 *
 * Never asks for or stores a user's Gmail password.
 */
sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String, val email: String?) : DriveAuthOutcome()
    data class ResolutionRequired(val intentSenderRequest: IntentSenderRequest) : DriveAuthOutcome()
    data class Error(val message: String, val isConfigMissing: Boolean = false) : DriveAuthOutcome()
}

class GoogleAuthManager(
    private val context: Context,
    private val securityPreferences: SecurityPreferences
) {
    private val authorizationClient by lazy { Identity.getAuthorizationClient(context) }

    val driveScope = Scope("https://www.googleapis.com/auth/drive.appdata")

    fun resolveWebClientId(): String {
        val fromBuildConfig = runCatching { BuildConfig.GOOGLE_OAUTH_CLIENT_ID }.getOrDefault("").trim()
        if (fromBuildConfig.isNotEmpty() && !fromBuildConfig.startsWith("YOUR_GOOGLE_OAUTH")) {
            return fromBuildConfig
        }
        return context.getString(R.string.google_oauth_web_client_id).trim()
    }

    val isOAuthConfigured: Boolean
        get() = resolveWebClientId().isNotEmpty()

    val connectedEmail: String?
        get() = securityPreferences.getConnectedGoogleEmail()

    val connectedName: String?
        get() = securityPreferences.getConnectedGoogleName()

    /**
     * Step 1: Identify user's Google account email via official Credential Manager UI.
     */
    suspend fun signInWithGoogle(activity: Activity): Result<Pair<String, String?>> =
        withContext(Dispatchers.Main) {
            val clientId = resolveWebClientId()
            if (clientId.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Google OAuth Web Client ID is not configured yet. Add GOOGLE_OAUTH_CLIENT_ID in Secrets or google_oauth_web_client_id in strings.xml."
                    )
                )
            }
            try {
                val option = GetSignInWithGoogleOption.Builder(clientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val credentialManager = CredentialManager.create(activity)
                val response = credentialManager.getCredential(activity, request)
                val credential = GoogleIdTokenCredential.createFrom(response.credential.data)
                val email = credential.id.ifBlank { extractEmailFromJwt(credential.idToken) }
                val name = credential.displayName
                securityPreferences.saveConnectedGoogleAccount(email, name)
                Result.success(email to name)
            } catch (e: GetCredentialException) {
                Result.failure(Exception(e.errorMessage?.toString() ?: "Google Sign-In cancelled or failed."))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Step 2: Request a real short-lived OAuth 2.0 access token for Google Drive appDataFolder.
     */
    suspend fun requestDriveAccessToken(): DriveAuthOutcome {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveScope))
            .build()

        return try {
            val result = suspendCancellableCoroutine<AuthorizationResult> { cont ->
                authorizationClient.authorize(request)
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
            handleAuthorizationResult(result)
        } catch (e: Exception) {
            DriveAuthOutcome.Error(
                message = e.message ?: "Unable to authorize Google Drive access.",
                isConfigMissing = !isOAuthConfigured
            )
        }
    }

    fun handleAuthorizationResult(result: AuthorizationResult): DriveAuthOutcome {
        val pendingIntent = result.pendingIntent
        if (result.hasResolution() && pendingIntent != null) {
            val req = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            return DriveAuthOutcome.ResolutionRequired(req)
        }
        val token = result.accessToken
        if (!token.isNullOrBlank()) {
            return DriveAuthOutcome.Authorized(
                accessToken = token,
                email = securityPreferences.getConnectedGoogleEmail()
            )
        }
        return DriveAuthOutcome.Error("Google Drive did not return a valid OAuth access token.")
    }

    fun parseActivityResultIntent(data: android.content.Intent?): DriveAuthOutcome {
        if (data == null) return DriveAuthOutcome.Error("Drive authorization cancelled.")
        return try {
            val result = authorizationClient.getAuthorizationResultFromIntent(data)
            handleAuthorizationResult(result)
        } catch (e: Exception) {
            DriveAuthOutcome.Error(e.message ?: "Drive authorization failed.")
        }
    }

    fun disconnect() {
        securityPreferences.saveConnectedGoogleAccount(null, null)
        // Best-effort clear of cached OAuth token via Play Services occurs naturally on sign-out.
    }

    private fun extractEmailFromJwt(idToken: String): String {
        return runCatching {
            val parts = idToken.split(".")
            if (parts.size < 2) return ""
            val payload = String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
            JSONObject(payload).optString("email", "")
        }.getOrDefault("")
    }
}
