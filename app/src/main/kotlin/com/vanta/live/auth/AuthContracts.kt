package com.vanta.live.auth

/**
 * Stable, UI-facing contracts for authentication and the YouTube integration.
 *
 * These types are deliberately free of Android and networking details so that
 * the UI layer never depends on how tokens are obtained or how REST calls are
 * shaped. Implementations live in the auth package and are owned separately.
 */

/** A YouTube channel as displayed in the app. */
data class ChannelProfile(
    val id: String,
    val title: String,
    val handle: String? = null,
    val avatarUrl: String? = null,
    val subscriberCount: Long? = null,
    val subscriberCountHidden: Boolean = false,
    val videoCount: Long? = null,
    val viewCount: Long? = null,
)

/** Where a broadcast is published. */
enum class StreamPrivacy(val apiValue: String) {
    PUBLIC("public"),
    UNLISTED("unlisted"),
    PRIVATE("private"),
}

/** Output shape of the composed stream. */
enum class StreamAspect(val label: String, val widthRatio: Int, val heightRatio: Int) {
    LANDSCAPE("16:9", 16, 9),
    PORTRAIT("9:16", 9, 16),
}

/**
 * Statistics that can only be attributed to broadcasts VANTA created itself.
 *
 * There is intentionally no fallback to whole-channel totals here: a null value
 * with an [unavailableReason] is the honest representation when the YouTube
 * Analytics API cannot provide an attributable figure.
 */
data class LivestreamStats(
    val vantaViews: Long? = null,
    val vantaSubscribersGained: Long? = null,
    val unavailableReason: String? = null,
)

/** One historical broadcast created through VANTA. */
data class BroadcastHistoryItem(
    val broadcastId: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val startedAtIso: String? = null,
    val durationMs: Long? = null,
    val viewCount: Long? = null,
    val status: BroadcastStatus = BroadcastStatus.UNKNOWN,
    val watchUrl: String? = null,
)

enum class BroadcastStatus { LIVE, UPCOMING, COMPLETE, ERROR, UNKNOWN }

/** Dashboard data that is fetched after sign-in. */
data class DashboardState(
    val stats: LivestreamStats = LivestreamStats(),
    val history: List<BroadcastHistoryItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

/** Input for creating a real YouTube live broadcast + stream pair. */
data class LiveStreamDraft(
    val title: String,
    val description: String,
    val privacy: StreamPrivacy,
    val aspect: StreamAspect,
    val sceneId: String? = null,
    val scheduledStartIso: String? = null,
    val madeForKids: Boolean = false,
)

/** Result of a successful YouTube live broadcast + stream creation. */
data class CreatedBroadcast(
    val broadcastId: String,
    val streamId: String,
    val title: String,
    val rtmpUrl: String,
    val streamKey: String,
    val watchUrl: String? = null,
    val aspect: StreamAspect = StreamAspect.LANDSCAPE,
)

/**
 * The YouTube operations the UI is allowed to call. Implemented as a thin
 * REST client over the Data API v3 and the Analytics API.
 */
interface YouTubeService {
    suspend fun channelProfile(): ApiResult<ChannelProfile>
    suspend fun recentBroadcasts(maxResults: Int = 20): ApiResult<List<BroadcastHistoryItem>>
    suspend fun livestreamStats(): ApiResult<LivestreamStats>
    suspend fun createBroadcast(draft: LiveStreamDraft): ApiResult<CreatedBroadcast>
    suspend fun endBroadcast(broadcastId: String): ApiResult<Unit>
}

/** Authentication lifecycle exposed to the UI. */
sealed interface AuthState {
    /** Startup: restoring a previously authorised account. */
    data object Initializing : AuthState

    /** No Google account is authorised. */
    data object SignedOut : AuthState

    /** Authorised; [profile] is null while the channel request is in flight. */
    data class SignedIn(
        val accountName: String,
        val profile: ChannelProfile?,
        val profileError: String? = null,
    ) : AuthState

    /** A user-recoverable failure worth surfacing on the login screen. */
    data class Error(val message: String, val retryable: Boolean = true) : AuthState
}

/** Outcome wrapper that keeps error text out of logs. */
sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val message: String, val recoverable: Boolean = true) : ApiResult<Nothing>
}

/** Token provider used by the YouTube client. Never persisted in plaintext. */
fun interface AccessTokenProvider {
    /**
     * Returns a fresh short-lived OAuth access token, or null when the account
     * has been revoked or no network is available.
     */
    suspend fun accessToken(forceRefresh: Boolean): String?
}
