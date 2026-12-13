package com.vanta.live.auth

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.vanta.live.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** OAuth scopes requested by the single Google Sign-In flow. */
internal val YOUTUBE_SCOPE_URIS: List<String> = listOf(
    "https://www.googleapis.com/auth/youtube",
    "https://www.googleapis.com/auth/youtube.readonly",
    "https://www.googleapis.com/auth/yt-analytics.readonly",
)

/**
 * Owns classic Google Sign-In and short-lived OAuth access tokens.
 *
 * The access token is cached in memory only. Nothing sensitive is persisted:
 * [AccountStore] holds just email, display name and channel id.
 */
class GoogleAuthController(context: Context) : AccessTokenProvider {

    sealed interface SignInResult {
        data class Success(val account: GoogleSignInAccount) : SignInResult
        data object Cancelled : SignInResult
        data class Failure(val message: String, val retryable: Boolean) : SignInResult
    }

    private val appContext = context.applicationContext
    private val accountStore = AccountStore(appContext)

    private val signInOptions: GoogleSignInOptions =
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .apply {
                // Only supplied when CI/local configuration provides one. The
                // classic Android OAuth client (package + SHA-1) is sufficient
                // for GoogleAuthUtil access tokens.
                if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()) {
                    requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                }
            }
            .requestScopes(*YOUTUBE_SCOPE_URIS.map { Scope(it) }.toTypedArray())
            .build()

    private val signInClient: GoogleSignInClient =
        GoogleSignIn.getClient(appContext, signInOptions)

    private val tokenMutex = Mutex()
    private val tokenLock = Any()
    private var cachedToken: String? = null
    private var cachedTokenExpiresAtMs: Long = 0L
    private var cachedTokenAccountName: String? = null

    @Volatile
    private var cachedAccount: GoogleSignInAccount? = null

    val storedAccount: AccountStore.StoredAccount?
        get() = accountStore.account

    fun signInIntent(): Intent = signInClient.signInIntent

    /**
     * Synchronous restore used at startup. Also refreshes the non-secret
     * account metadata if the store was empty (for example after an upgrade).
     */
    fun lastSignedInAccount(): GoogleSignInAccount? {
        val account = try {
            GoogleSignIn.getLastSignedInAccount(appContext)
        } catch (_: Exception) {
            null
        }
        if (account != null) {
            cachedAccount = account
            accountStore.save(account.email, account.displayName)
        }
        return account
    }

    suspend fun handleSignInResult(data: Intent?): SignInResult {
        if (data == null) {
            return SignInResult.Failure(
                "Google Sign-In returned no result. Try signing in again.",
                retryable = true,
            )
        }
        return try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data).await()
            if (account == null) {
                SignInResult.Failure(
                    "Google Sign-In did not return an account. Try again.",
                    retryable = true,
                )
            } else {
                cachedAccount = account
                // Persist only identity metadata, never tokens.
                accountStore.save(account.email, account.displayName)
                SignInResult.Success(account)
            }
        } catch (e: ApiException) {
            signInFailure(e.statusCode)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SignInResult.Failure(
                "Google Sign-In failed. Check your internet connection and try again.",
                retryable = true,
            )
        }
    }

    fun updateChannelId(channelId: String) {
        accountStore.updateChannelId(channelId)
    }

    /** Clears in-memory tokens and non-secret account metadata immediately. */
    fun clearLocalAccount() {
        synchronized(tokenLock) { clearTokenLocked() }
        cachedAccount = null
        accountStore.clear()
    }

    suspend fun signOut() {
        clearLocalAccount()
        try {
            signInClient.signOut().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Local state is already cleared. A failed server-side sign-out must
            // never leave the UI appearing signed in.
        }
    }

    override suspend fun accessToken(forceRefresh: Boolean): String? = tokenMutex.withLock {
        val googleAccount = currentAccount() ?: return@withLock null
        val androidAccount = androidAccountFor(googleAccount) ?: return@withLock null
        val accountName = androidAccount.name

        val cached = synchronized(tokenLock) {
            if (!forceRefresh &&
                cachedToken != null &&
                cachedTokenAccountName == accountName &&
                System.currentTimeMillis() < cachedTokenExpiresAtMs
            ) {
                cachedToken
            } else {
                null
            }
        }
        if (cached != null) return@withLock cached

        withContext(Dispatchers.IO) {
            try {
                if (forceRefresh) {
                    runCatching { GoogleAuthUtil.invalidateToken(appContext, accountName, TOKEN_SCOPE) }
                }
                val token = GoogleAuthUtil.getToken(appContext, accountName, TOKEN_SCOPE)
                synchronized(tokenLock) {
                    cachedToken = token
                    cachedTokenAccountName = accountName
                    // The scope-form token response has no expiry. Be
                    // conservative and refresh well before Google's ~60 min.
                    cachedTokenExpiresAtMs = System.currentTimeMillis() + TOKEN_TTL_MS
                }
                token
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Revoked consent, network loss and Play Services failures all
                // surface as null so the UI can show an honest message.
                null
            }
        }
    }

    private fun currentAccount(): GoogleSignInAccount? {
        cachedAccount?.let { return it }
        return lastSignedInAccount()
    }

    private fun androidAccountFor(googleAccount: GoogleSignInAccount): Account? =
        googleAccount.account
            ?: googleAccount.email
                ?.takeIf { it.isNotBlank() }
                ?.let { Account(it, GOOGLE_ACCOUNT_TYPE) }

    private fun signInFailure(statusCode: Int): SignInResult = when (statusCode) {
        GoogleSignInStatusCodes.SIGN_IN_CANCELLED,
        CommonStatusCodes.CANCELED -> SignInResult.Cancelled

        CommonStatusCodes.NETWORK_ERROR -> SignInResult.Failure(
            "Couldn't reach Google. Check your internet connection and try again.",
            retryable = true,
        )

        CommonStatusCodes.DEVELOPER_ERROR -> SignInResult.Failure(
            "Google Sign-In is not configured for this build. Register this app's package name " +
                "and signing SHA-1 as an Android OAuth client in Google Cloud, and enable the " +
                "YouTube Data API v3.",
            retryable = false,
        )

        GoogleSignInStatusCodes.SIGN_IN_FAILED -> SignInResult.Failure(
            "Google Sign-In failed. Check that the app's OAuth client and YouTube Data API v3 " +
                "are configured in Google Cloud, then try again.",
            retryable = true,
        )

        else -> SignInResult.Failure(
            "Google Sign-In failed (code $statusCode). Check your connection and Google Cloud " +
                "OAuth configuration, then try again.",
            retryable = true,
        )
    }

    private fun clearTokenLocked() {
        cachedToken = null
        cachedTokenAccountName = null
        cachedTokenExpiresAtMs = 0L
    }

    private companion object {
        const val TOKEN_TTL_MS = 45L * 60L * 1000L
        const val GOOGLE_ACCOUNT_TYPE = "com.google"
        val TOKEN_SCOPE: String = "oauth2:" + YOUTUBE_SCOPE_URIS.joinToString(" ")
    }
}
