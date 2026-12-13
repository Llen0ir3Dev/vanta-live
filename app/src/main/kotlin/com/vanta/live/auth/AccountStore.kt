package com.vanta.live.auth

import android.content.Context

/**
 * Non-secret account metadata only.
 *
 * OAuth access tokens, refresh tokens and client secrets must never be written
 * here. The email and display name exist purely so the login screen can greet a
 * returning user before the channel request finishes.
 */
class AccountStore(context: Context) {

    data class StoredAccount(
        val email: String?,
        val displayName: String?,
        val channelId: String?,
    )

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val account: StoredAccount?
        get() {
            val email = prefs.getString(KEY_EMAIL, null)
            val displayName = prefs.getString(KEY_DISPLAY_NAME, null)
            val channelId = prefs.getString(KEY_CHANNEL_ID, null)
            if (email.isNullOrBlank() && displayName.isNullOrBlank() && channelId.isNullOrBlank()) {
                return null
            }
            return StoredAccount(email, displayName, channelId)
        }

    fun save(email: String?, displayName: String?, channelId: String? = null) {
        val existing = account
        // Keep a previously resolved channel id only for the same account.
        val nextChannelId = channelId
            ?: existing?.channelId?.takeIf { existing.email == email }
        prefs.edit()
            .putString(KEY_EMAIL, email)
            .putString(KEY_DISPLAY_NAME, displayName)
            .putString(KEY_CHANNEL_ID, nextChannelId)
            .apply()
    }

    fun updateChannelId(channelId: String) {
        if (channelId.isBlank()) return
        prefs.edit().putString(KEY_CHANNEL_ID, channelId).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "vanta_account_v2"
        const val KEY_EMAIL = "email"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_CHANNEL_ID = "channel_id"
    }
}
