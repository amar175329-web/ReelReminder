package com.reelreminder.app.cloud

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

sealed interface CloudAuthOutcome {
    data class Authorized(val accessToken: String) : CloudAuthOutcome
    data class NeedsConsent(val pendingIntent: PendingIntent) : CloudAuthOutcome
    data class Failed(val message: String) : CloudAuthOutcome
}

/**
 * Thin wrapper around Android Identity AuthorizationClient requesting ONLY
 * the non-sensitive `drive.appdata` scope. Tokens are kept in memory only and
 * never persisted to disk or logged.
 */
object CloudAuthHelper {
    private val driveScope = Scope(RestDriveAppDataClient.DRIVE_APPDATA_SCOPE)

    @Volatile
    private var inMemoryToken: String? = null

    fun cachedToken(): String? = inMemoryToken

    fun clearInMemoryToken() {
        inMemoryToken = null
    }

    private fun buildRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveScope))
            .build()

    suspend fun authorize(context: Context): CloudAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val client = Identity.getAuthorizationClient(context.applicationContext)
            client.authorize(buildRequest())
                .addOnSuccessListener { result ->
                    if (result.hasResolution()) {
                        val pi = result.pendingIntent
                        if (pi != null) {
                            cont.resume(CloudAuthOutcome.NeedsConsent(pi))
                        } else {
                            cont.resume(CloudAuthOutcome.Failed("Google authorization screen unavailable."))
                        }
                    } else {
                        val token = result.accessToken
                        if (!token.isNullOrBlank()) {
                            inMemoryToken = token
                            cont.resume(CloudAuthOutcome.Authorized(token))
                        } else {
                            cont.resume(CloudAuthOutcome.Failed("Google did not return an access token."))
                        }
                    }
                }
                .addOnFailureListener { err ->
                    val friendly = mapAuthError(err)
                    cont.resume(CloudAuthOutcome.Failed(friendly))
                }
        }

    /**
     * Silent-only token acquisition for WorkManager background backup.
     * Returns null if consent UI would be required or Play Services fails.
     */
    suspend fun authorizeSilently(context: Context): String? {
        return when (val outcome = authorize(context)) {
            is CloudAuthOutcome.Authorized -> outcome.accessToken
            is CloudAuthOutcome.NeedsConsent -> null
            is CloudAuthOutcome.Failed -> null
        }
    }

    fun extractTokenFromIntent(context: Context, data: Intent?): Result<String> {
        if (data == null) return Result.failure(IllegalStateException("Authorization cancelled."))
        return runCatching {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                throw IllegalStateException("Google did not return an access token.")
            }
            inMemoryToken = token
            token
        }
    }

    /**
     * Clears a stale/expired access token from memory and Play Services' local cache,
     * then attempts a single silent refresh without launching consent UI.
     */
    suspend fun invalidateAndRefreshSilently(context: Context, staleToken: String): String? {
        val appCtx = context.applicationContext
        if (inMemoryToken == staleToken) {
            inMemoryToken = null
        }
        suspendCancellableCoroutine<Unit> { cont ->
            Identity.getAuthorizationClient(appCtx)
                .clearToken(ClearTokenRequest.builder().setToken(staleToken).build())
                .addOnCompleteListener { cont.resume(Unit) }
        }
        return authorizeSilently(appCtx)
    }

    /**
     * Disconnects Google Drive: clears cached token via Play Services, attempts
     * RFC 7009 token revocation over HTTPS, cancels WorkManager, and updates local prefs.
     */
    suspend fun disconnect(context: Context) {
        val appCtx = context.applicationContext
        val tokenToRevoke = inMemoryToken ?: authorizeSilently(appCtx)
        inMemoryToken = null

        if (!tokenToRevoke.isNullOrBlank()) {
            // Clear token from Play Services local cache.
            suspendCancellableCoroutine<Unit> { cont ->
                Identity.getAuthorizationClient(appCtx)
                    .clearToken(ClearTokenRequest.builder().setToken(tokenToRevoke).build())
                    .addOnCompleteListener { cont.resume(Unit) }
            }
            // Best-effort OAuth 2.0 RFC 7009 token revocation (no client secret needed).
            withContext(Dispatchers.IO) {
                runCatching {
                    val body = "token=${URLEncoder.encode(tokenToRevoke, "UTF-8")}".toByteArray(Charsets.UTF_8)
                    val conn = (URL("https://oauth2.googleapis.com/revoke").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 8_000
                        readTimeout = 8_000
                        instanceFollowRedirects = false
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    }
                    try {
                        conn.outputStream.use { it.write(body) }
                        conn.responseCode
                    } finally {
                        conn.disconnect()
                    }
                }
            }
        }

        CloudBackupScheduler.cancel(appCtx)
        val prefs = CloudBackupPrefs(appCtx)
        val cur = prefs.load()
        prefs.save(cur.copy(connected = false, lastError = null))
    }

    private fun mapAuthError(err: Throwable): String {
        val code = (err as? ApiException)?.statusCode
        return when (code) {
            10 -> "Google Cloud OAuth setup needed for com.reelreminder.app (check SHA-1 in Cloud Console)."
            12500 -> "Google sign-in failed. Make sure this account is listed as a Test User in Google Cloud."
            12501 -> "Google sign-in cancelled."
            7 -> "Network error while connecting to Google Drive."
            else -> err.message?.take(140)?.ifBlank { null } ?: "Google Drive authorization failed."
        }
    }
}
