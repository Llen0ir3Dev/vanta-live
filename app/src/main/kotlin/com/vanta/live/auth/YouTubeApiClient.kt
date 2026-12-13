package com.vanta.live.auth

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

private const val DATA_API_BASE = "https://www.googleapis.com/youtube/v3"

// Kept for completeness: no Analytics API report can attribute viewers to this
// app, so the client intentionally does not call it.
private const val ANALYTICS_API_BASE = "https://youtubeanalytics.googleapis.com/v2"

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val EMPTY_REQUEST_BODY = ByteArray(0).toRequestBody(JSON_MEDIA_TYPE)

private const val MSG_NETWORK =
    "Couldn't reach YouTube. Check your internet connection and try again."
private const val MSG_TOKEN_UNAVAILABLE =
    "YouTube authorisation is unavailable. Check your connection or sign in again."
private const val MSG_UNEXPECTED =
    "YouTube returned a response VANTA could not read. Try again."
private const val MSG_FORBIDDEN =
    "This Google account cannot access that YouTube feature. Sign in with a channel that " +
        "has permission, and make sure YouTube Data API v3 is enabled in your Google Cloud " +
        "project."
private const val MSG_NO_CHANNEL =
    "No YouTube channel is linked to this Google account. Create a channel or sign in with " +
        "another account."
private const val MSG_BROADCAST_FORBIDDEN =
    "This Google account cannot list YouTube broadcasts. Sign in with the channel that owns " +
        "them, and make sure YouTube Data API v3 is enabled in your Google Cloud project."
private const val ATTRIBUTION_REASON =
    "YouTube does not expose per-app attribution. VANTA cannot separate views or subscribers " +
        "that came from VANTA streams from other channel activity, so these figures are " +
        "unavailable."

/**
 * Thin REST client over YouTube Data API v3.
 *
 * The Analytics API is not called for attribution because no reliable per-app
 * dimension exists. View counts are only ever summed for broadcasts recorded in
 * VANTA's own on-device ledger.
 */
class YouTubeApiClient(
    private val tokens: AccessTokenProvider,
    filesDir: File,
    private val httpClient: OkHttpClient = defaultHttpClient(),
) : YouTubeService {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }
    private val ledger = BroadcastLedger(filesDir)

    fun close() {
        httpClient.dispatcher.executorService.shutdown()
        httpClient.connectionPool.evictAll()
    }

    override suspend fun channelProfile(): ApiResult<ChannelProfile> {
        val response = execute(
            path = "channels",
            query = listOf("part" to "snippet,statistics", "mine" to "true"),
            forbiddenMessage = "This Google account cannot read the linked YouTube channel. " +
                "Sign in with the channel owner account, and make sure YouTube Data API v3 " +
                "is enabled in your Google Cloud project.",
        )
        return when (response) {
            is ApiResult.Failure -> response
            is ApiResult.Success -> try {
                val body = json.decodeFromJsonElement(
                    ChannelListResponse.serializer(),
                    response.value,
                )
                val channel = body.items.firstOrNull()
                if (channel == null) {
                    ApiResult.Failure(MSG_NO_CHANNEL, recoverable = false)
                } else {
                    ApiResult.Success(channel.toProfile())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ApiResult.Failure(MSG_UNEXPECTED, recoverable = true)
            }
        }
    }

    override suspend fun recentBroadcasts(maxResults: Int): ApiResult<List<BroadcastHistoryItem>> {
        val limit = maxResults.coerceIn(1, 50)
        val response = execute(
            path = "liveBroadcasts",
            query = listOf(
                "part" to "snippet,status,contentDetails",
                "mine" to "true",
                "maxResults" to limit.toString(),
            ),
            forbiddenMessage = MSG_BROADCAST_FORBIDDEN,
        )
        val broadcasts = when (response) {
            is ApiResult.Failure -> return response
            is ApiResult.Success -> try {
                json.decodeFromJsonElement(
                    BroadcastListResponse.serializer(),
                    response.value,
                ).items
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return ApiResult.Failure(MSG_UNEXPECTED, recoverable = true)
            }
        }
        if (broadcasts.isEmpty()) return ApiResult.Success(emptyList())

        val ids = broadcasts.map { it.id }.filter { it.isNotBlank() }.distinct()
        val videos = when (val details = fetchVideoDetails(ids)) {
            is ApiResult.Failure -> return details
            is ApiResult.Success -> details.value
        }

        val history = broadcasts
            .asSequence()
            .filter { it.id.isNotBlank() }
            .map { it.toHistory(videos[it.id]) }
            .sortedWith(
                compareByDescending<BroadcastHistoryItem> {
                    parseIsoInstantMs(it.startedAtIso) ?: Long.MIN_VALUE
                }.thenByDescending { it.broadcastId },
            )
            .toList()
        return ApiResult.Success(history)
    }

    override suspend fun livestreamStats(): ApiResult<LivestreamStats> {
        val entries = ledger.entries()
        if (entries.isEmpty()) {
            return ApiResult.Success(LivestreamStats(unavailableReason = ATTRIBUTION_REASON))
        }
        val ids = entries.map { it.broadcastId }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) {
            return ApiResult.Success(LivestreamStats(unavailableReason = ATTRIBUTION_REASON))
        }
        val videos = when (val result = fetchVideoDetails(ids)) {
            is ApiResult.Failure -> return ApiResult.Failure(
                "Could not load view counts for broadcasts VANTA created. ${result.message}",
                recoverable = result.recoverable,
            )
            is ApiResult.Success -> result.value
        }
        val found = ids.mapNotNull { videos[it] }
        if (found.isEmpty()) {
            return ApiResult.Success(
                LivestreamStats(
                    unavailableReason = "VANTA's local broadcast ledger has ${entries.size} " +
                        "recorded broadcast(s), but YouTube returned no view data for them. " +
                        ATTRIBUTION_REASON,
                ),
            )
        }
        val views = found.sumOf { it.statistics?.viewCount.toCountOrNull() ?: 0L }
        return ApiResult.Success(
            LivestreamStats(
                vantaViews = views,
                vantaSubscribersGained = null,
                unavailableReason = "Views are summed only for broadcasts VANTA created on " +
                    "this device and saved in its local ledger. YouTube does not expose " +
                    "per-app attribution, so subscriber gains and other channel-wide metrics " +
                    "are excluded.",
            ),
        )
    }

    override suspend fun createBroadcast(draft: LiveStreamDraft): ApiResult<CreatedBroadcast> {
        val title = draft.title.trim().ifBlank { "VANTA Live" }.take(MAX_TITLE_LENGTH)
        val description = draft.description.take(MAX_DESCRIPTION_LENGTH)
        val startIso = draft.scheduledStartIso?.takeIf { it.isNotBlank() } ?: nowRfc3339()

        val createBroadcastJson = json.encodeToString(
            CreateBroadcastBody.serializer(),
            CreateBroadcastBody(
                snippet = BroadcastSnippetBody(
                    title = title,
                    description = description,
                    scheduledStartTime = startIso,
                ),
                status = BroadcastStatusBody(
                    privacyStatus = draft.privacy.apiValue,
                    selfDeclaredMadeForKids = draft.madeForKids,
                ),
                contentDetails = BroadcastContentBody(
                    enableAutoStart = true,
                    enableAutoStop = true,
                    monitorStream = MonitorStreamBody(enableMonitorStream = false),
                ),
            ),
        )
        val created = execute(
            path = "liveBroadcasts",
            query = listOf("part" to "snippet,status,contentDetails"),
            method = "POST",
            body = createBroadcastJson,
        )
        val broadcastId = when (created) {
            is ApiResult.Failure -> return created
            is ApiResult.Success -> try {
                json.decodeFromJsonElement(CreatedBroadcastDto.serializer(), created.value).id
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return ApiResult.Failure(MSG_UNEXPECTED, recoverable = true)
            }
        }
        if (broadcastId.isBlank()) {
            return ApiResult.Failure(
                "YouTube did not return a broadcast id. Try again.",
                recoverable = true,
            )
        }

        val createStreamJson = json.encodeToString(
            CreateStreamBody.serializer(),
            CreateStreamBody(
                snippet = StreamSnippetBody(title = title),
                cdn = StreamCdnBody(
                    frameRate = "30fps",
                    resolution = resolutionFor(draft.aspect),
                    ingestionType = "rtmp",
                ),
                status = StreamStatusBody(streamStatus = "active"),
            ),
        )
        val streamResponse = execute(
            path = "liveStreams",
            query = listOf("part" to "snippet,cdn,status"),
            method = "POST",
            body = createStreamJson,
        )
        val stream = when (streamResponse) {
            is ApiResult.Failure -> return streamResponse
            is ApiResult.Success -> try {
                json.decodeFromJsonElement(CreatedStreamDto.serializer(), streamResponse.value)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return ApiResult.Failure(MSG_UNEXPECTED, recoverable = true)
            }
        }
        if (stream.id.isBlank()) {
            return ApiResult.Failure(
                "YouTube did not return a stream id. Open YouTube Studio to finish setup.",
                recoverable = false,
            )
        }

        val bind = execute(
            path = "liveBroadcasts/bind",
            query = listOf(
                "part" to "id,status",
                "id" to broadcastId,
                "streamId" to stream.id,
            ),
            method = "POST",
            body = "",
        )
        if (bind is ApiResult.Failure) return bind

        val rtmpUrl = stream.cdn?.ingestionInfo?.ingestionAddress.orEmpty()
        val streamKey = stream.cdn?.ingestionInfo?.streamName.orEmpty()
        if (rtmpUrl.isBlank() || streamKey.isBlank()) {
            return ApiResult.Failure(
                "YouTube created and bound the stream but did not return RTMP details. " +
                    "Open YouTube Studio to copy the stream URL and key.",
                recoverable = false,
            )
        }

        ledger.record(
            LedgerEntry(
                broadcastId = broadcastId,
                title = title,
                startedAtIso = startIso,
                sceneId = draft.sceneId,
                streamId = stream.id,
            ),
        )
        return ApiResult.Success(
            CreatedBroadcast(
                broadcastId = broadcastId,
                streamId = stream.id,
                title = title,
                rtmpUrl = rtmpUrl,
                streamKey = streamKey,
                watchUrl = "https://www.youtube.com/watch?v=$broadcastId",
                aspect = draft.aspect,
            ),
        )
    }

    override suspend fun endBroadcast(broadcastId: String): ApiResult<Unit> {
        if (broadcastId.isBlank()) {
            return ApiResult.Failure("Broadcast id is missing.", recoverable = false)
        }
        return when (
            val response = execute(
                path = "liveBroadcasts/transition",
                query = listOf(
                    "part" to "status",
                    "id" to broadcastId,
                    "broadcastStatus" to "complete",
                ),
                method = "POST",
                body = "",
            )
        ) {
            is ApiResult.Failure -> response
            is ApiResult.Success -> ApiResult.Success(Unit)
        }
    }

    private suspend fun fetchVideoDetails(
        ids: List<String>,
    ): ApiResult<Map<String, VideoDto>> {
        if (ids.isEmpty()) return ApiResult.Success(emptyMap())
        val videos = mutableMapOf<String, VideoDto>()
        for (chunk in ids.chunked(VIDEO_IDS_PER_REQUEST)) {
            val response = execute(
                path = "videos",
                query = listOf(
                    "part" to "statistics,liveStreamingDetails",
                    "id" to chunk.joinToString(","),
                ),
            )
            when (response) {
                is ApiResult.Failure -> return response
                is ApiResult.Success -> {
                    val items = try {
                        json.decodeFromJsonElement(
                            VideoListResponse.serializer(),
                            response.value,
                        ).items
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        return ApiResult.Failure(MSG_UNEXPECTED, recoverable = true)
                    }
                    items.forEach { videos[it.id] = it }
                }
            }
        }
        return ApiResult.Success(videos)
    }

    private suspend fun execute(
        path: String,
        query: List<Pair<String, String>>,
        method: String = "GET",
        body: String? = null,
        forbiddenMessage: String? = null,
    ): ApiResult<JsonElement> {
        val token = tokens.accessToken(false)
            ?: return ApiResult.Failure(MSG_TOKEN_UNAVAILABLE, recoverable = true)
        val url = apiUrl(path, query)
        val first = send(url, method, body, token, forbiddenMessage)
        if (first is HttpOutcome.Failure && first.authFailure) {
            val refreshed = tokens.accessToken(true)
                ?: return ApiResult.Failure(
                    "Your YouTube session expired. Sign in again to continue.",
                    recoverable = true,
                )
            val second = send(url, method, body, refreshed, forbiddenMessage)
            return second.toApiResult()
        }
        return first.toApiResult()
    }

    private suspend fun send(
        url: HttpUrl,
        method: String,
        body: String?,
        token: String,
        forbiddenMessage: String?,
    ): HttpOutcome = withContext(Dispatchers.IO) {
        val requestBody: RequestBody? = when {
            body != null -> body.toRequestBody(JSON_MEDIA_TYPE)
            method == "POST" -> EMPTY_REQUEST_BODY
            else -> null
        }
        val request = try {
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .method(method, requestBody)
                .build()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withContext HttpOutcome.Failure(
                ApiResult.Failure("Could not build the YouTube request.", recoverable = false),
            )
        }

        try {
            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val element = if (text.isBlank()) {
                        JsonNull
                    } else {
                        json.parseToJsonElement(text)
                    }
                    HttpOutcome.Success(element)
                } else {
                    val parsed = parseApiError(text)
                    HttpOutcome.Failure(
                        failure = mapHttpFailure(response.code, parsed, forbiddenMessage),
                        authFailure = isAuthFailure(response.code, parsed),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            HttpOutcome.Failure(ApiResult.Failure(MSG_NETWORK, recoverable = true))
        } catch (_: Exception) {
            HttpOutcome.Failure(ApiResult.Failure(MSG_UNEXPECTED, recoverable = true))
        }
    }

    private fun apiUrl(path: String, query: List<Pair<String, String>>): HttpUrl {
        val builder = DATA_API_BASE.toHttpUrl().newBuilder().addPathSegments(path)
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build()
    }

    private fun parseApiError(text: String): ParsedApiError? {
        if (text.isBlank()) return null
        return try {
            val element = json.parseToJsonElement(text)
            val envelope = json.decodeFromJsonElement(
                ApiErrorEnvelope.serializer(),
                element,
            )
            val error = envelope.error ?: return null
            val reasons = error.errors
                .mapNotNull { it.reason?.takeIf { reason -> reason.isNotBlank() } }
            val quota = reasons.any { it in QUOTA_REASONS } ||
                error.status?.equals("RESOURCE_EXHAUSTED", ignoreCase = true) == true ||
                error.message?.contains("quota", ignoreCase = true) == true
            val rateLimited = reasons.any { it in RATE_LIMIT_REASONS }
            val misconfigured = reasons.any { it in CONFIG_REASONS }
            ParsedApiError(
                reasons = reasons,
                quota = quota,
                rateLimited = rateLimited,
                misconfigured = misconfigured,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun isAuthFailure(code: Int, error: ParsedApiError?): Boolean = when (code) {
        401 -> true
        403 -> error == null || (!error.quota && !error.rateLimited && !error.misconfigured)
        else -> false
    }

    private fun mapHttpFailure(
        code: Int,
        error: ParsedApiError?,
        forbiddenMessage: String?,
    ): ApiResult.Failure {
        val reason = error?.reasons?.firstOrNull()
        return when (code) {
            401 -> ApiResult.Failure(
                "Your YouTube session expired. Sign in again to continue.",
                recoverable = true,
            )

            403 -> when {
                error?.quota == true -> ApiResult.Failure(
                    "YouTube API quota exceeded. Try again after the daily quota resets, or " +
                        "request a higher quota in Google Cloud.",
                    recoverable = false,
                )

                error?.rateLimited == true -> ApiResult.Failure(
                    "YouTube is rate limiting requests. Try again shortly.",
                    recoverable = true,
                )

                error?.misconfigured == true -> ApiResult.Failure(
                    "YouTube Data API v3 is not enabled for this app's Google Cloud project, " +
                        "or the Android OAuth client is not registered for this build's SHA-1. " +
                        "Enable the API and register the signing certificate, then try again.",
                    recoverable = false,
                )

                reason == "liveStreamingNotEnabled" ||
                    reason == "liveStreamingNotEnabledForChannel" -> ApiResult.Failure(
                    "Live streaming is not enabled for this YouTube channel. Enable it in " +
                        "YouTube Studio and try again.",
                    recoverable = false,
                )

                else -> ApiResult.Failure(
                    forbiddenMessage ?: MSG_FORBIDDEN,
                    recoverable = true,
                )
            }

            404 -> ApiResult.Failure("Broadcast not found", recoverable = false)
            429 -> ApiResult.Failure(
                "YouTube is rate limiting requests. Try again shortly.",
                recoverable = true,
            )

            in 500..599 -> ApiResult.Failure(
                "YouTube is temporarily unavailable. Try again in a moment.",
                recoverable = true,
            )

            400 -> ApiResult.Failure(badRequestMessage(reason), recoverable = true)
            else -> ApiResult.Failure(
                "YouTube request failed (HTTP $code). Try again.",
                recoverable = true,
            )
        }
    }

    private fun badRequestMessage(reason: String?): String = when (reason) {
        "invalidTitle" -> "YouTube rejected the broadcast title. Use a different title."
        "invalidDescription" ->
            "YouTube rejected the broadcast description. Shorten or change it."
        "invalidScheduledStartTime" ->
            "YouTube rejected the scheduled start time. Choose a valid future time."
        "liveStreamingNotEnabled" ->
            "Live streaming is not enabled for this YouTube channel."
        "insufficientPermissions", "forbidden" -> MSG_BROADCAST_FORBIDDEN
        null -> "YouTube rejected the request. Check the broadcast details and try again."
        else -> "YouTube rejected the request (${reason.take(64)}). " +
            "Check the details and try again."
    }

    private sealed interface HttpOutcome {
        data class Success(val body: JsonElement) : HttpOutcome
        data class Failure(
            val failure: ApiResult.Failure,
            val authFailure: Boolean = false,
        ) : HttpOutcome

        fun toApiResult(): ApiResult<JsonElement> = when (this) {
            is Success -> ApiResult.Success(body)
            is Failure -> failure
        }
    }
}

// __DATA_TYPES__

@Serializable
private data class ChannelListResponse(val items: List<ChannelDto> = emptyList())

@Serializable
private data class ChannelDto(
    val id: String = "",
    val snippet: ChannelSnippetDto? = null,
    val statistics: ChannelStatisticsDto? = null,
)

@Serializable
private data class ChannelSnippetDto(
    val title: String = "",
    val customUrl: String? = null,
    val thumbnails: ThumbnailsDto? = null,
)

@Serializable
private data class ChannelStatisticsDto(
    val subscriberCount: String? = null,
    val hiddenSubscriberCount: Boolean = false,
    val videoCount: String? = null,
    val viewCount: String? = null,
)

@Serializable
private data class ThumbnailsDto(
    val high: ThumbnailDto? = null,
    val medium: ThumbnailDto? = null,
    val default: ThumbnailDto? = null,
)

@Serializable
private data class ThumbnailDto(val url: String? = null)

@Serializable
private data class BroadcastListResponse(val items: List<BroadcastDto> = emptyList())

@Serializable
private data class BroadcastDto(
    val id: String = "",
    val snippet: BroadcastSnippetDto? = null,
    val status: BroadcastStatusDto? = null,
    val contentDetails: BroadcastContentDto? = null,
)

@Serializable
private data class BroadcastSnippetDto(
    val title: String = "",
    val description: String? = null,
    val scheduledStartTime: String? = null,
    val actualStartTime: String? = null,
    val actualEndTime: String? = null,
    val thumbnails: ThumbnailsDto? = null,
)

@Serializable
private data class BroadcastStatusDto(
    val lifeCycleStatus: String? = null,
    val privacyStatus: String? = null,
)

@Serializable
private data class BroadcastContentDto(
    val boundStreamId: String? = null,
    val actualStartTime: String? = null,
    val actualEndTime: String? = null,
)

@Serializable
private data class VideoListResponse(val items: List<VideoDto> = emptyList())

@Serializable
private data class VideoDto(
    val id: String = "",
    val statistics: VideoStatisticsDto? = null,
    val liveStreamingDetails: LiveStreamingDetailsDto? = null,
)

@Serializable
private data class VideoStatisticsDto(val viewCount: String? = null)

@Serializable
private data class LiveStreamingDetailsDto(
    val actualStartTime: String? = null,
    val actualEndTime: String? = null,
    val scheduledStartTime: String? = null,
)

@Serializable
private data class CreatedBroadcastDto(val id: String = "")

@Serializable
private data class CreatedStreamDto(
    val id: String = "",
    val cdn: StreamCdnDto? = null,
)

@Serializable
private data class StreamCdnDto(val ingestionInfo: IngestionInfoDto? = null)

@Serializable
private data class IngestionInfoDto(
    val ingestionAddress: String? = null,
    val streamName: String? = null,
)

@Serializable
private data class CreateBroadcastBody(
    val snippet: BroadcastSnippetBody,
    val status: BroadcastStatusBody,
    val contentDetails: BroadcastContentBody,
)

@Serializable
private data class BroadcastSnippetBody(
    val title: String,
    val description: String,
    val scheduledStartTime: String,
)

@Serializable
private data class BroadcastStatusBody(
    val privacyStatus: String,
    val selfDeclaredMadeForKids: Boolean,
)

@Serializable
private data class BroadcastContentBody(
    val enableAutoStart: Boolean,
    val enableAutoStop: Boolean,
    val monitorStream: MonitorStreamBody,
)

@Serializable
private data class MonitorStreamBody(val enableMonitorStream: Boolean)

@Serializable
private data class CreateStreamBody(
    val snippet: StreamSnippetBody,
    val cdn: StreamCdnBody,
    val status: StreamStatusBody,
)

@Serializable
private data class StreamSnippetBody(val title: String)

@Serializable
private data class StreamCdnBody(
    val frameRate: String,
    val resolution: String,
    val ingestionType: String,
)

@Serializable
private data class StreamStatusBody(val streamStatus: String)

@Serializable
private data class ApiErrorEnvelope(val error: ApiErrorDto? = null)

@Serializable
private data class ApiErrorDto(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
    val errors: List<ApiErrorDetailDto> = emptyList(),
)

@Serializable
private data class ApiErrorDetailDto(
    val reason: String? = null,
    val domain: String? = null,
)

private data class ParsedApiError(
    val reasons: List<String>,
    val quota: Boolean,
    val rateLimited: Boolean,
    val misconfigured: Boolean,
)

private val QUOTA_REASONS = setOf("quotaExceeded", "dailyLimitExceeded")
private val RATE_LIMIT_REASONS = setOf("rateLimitExceeded", "userRateLimitExceeded")
private val CONFIG_REASONS = setOf(
    "accessNotConfigured",
    "SERVICE_DISABLED",
    "API_KEY_INVALID",
    "keyInvalid",
)
private const val VIDEO_IDS_PER_REQUEST = 50
private const val MAX_TITLE_LENGTH = 100
private const val MAX_DESCRIPTION_LENGTH = 5000

private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .build()

private fun ChannelDto.toProfile(): ChannelProfile {
    val channelSnippet = snippet ?: ChannelSnippetDto()
    val thumbs = channelSnippet.thumbnails
    val stats = statistics
    val hidden = stats?.hiddenSubscriberCount == true
    return ChannelProfile(
        id = id,
        title = channelSnippet.title.takeIf { it.isNotBlank() } ?: "YouTube channel",
        handle = channelSnippet.customUrl?.takeIf { it.isNotBlank() },
        avatarUrl = thumbs?.high?.url ?: thumbs?.medium?.url ?: thumbs?.default?.url,
        subscriberCount = if (hidden) null else parseCount(stats?.subscriberCount),
        subscriberCountHidden = hidden,
        videoCount = parseCount(stats?.videoCount),
        viewCount = parseCount(stats?.viewCount),
    )
}

private fun BroadcastDto.toHistory(video: VideoDto?): BroadcastHistoryItem {
    val broadcastSnippet = snippet
    val live = video?.liveStreamingDetails
    val startIso = live?.actualStartTime
        ?: broadcastSnippet?.actualStartTime
        ?: contentDetails?.actualStartTime
        ?: broadcastSnippet?.scheduledStartTime
    val endIso = live?.actualEndTime
        ?: broadcastSnippet?.actualEndTime
        ?: contentDetails?.actualEndTime
    val thumbs = broadcastSnippet?.thumbnails
    return BroadcastHistoryItem(
        broadcastId = id,
        title = broadcastSnippet?.title?.takeIf { it.isNotBlank() } ?: "Untitled broadcast",
        thumbnailUrl = thumbs?.high?.url ?: thumbs?.medium?.url ?: thumbs?.default?.url,
        startedAtIso = startIso,
        durationMs = durationBetweenMs(startIso, endIso),
        viewCount = video?.statistics?.viewCount.toCountOrNull(),
        status = lifeCycleToStatus(status?.lifeCycleStatus),
        watchUrl = "https://www.youtube.com/watch?v=$id",
    )
}

/** Parses an ISO-8601 duration such as `PT1H2M3S`. */
internal fun parseIsoDurationMs(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Duration.parse(value).toMillis() }.getOrNull()
}

/** Parses a YouTube RFC3339 timestamp, accepting `Z` and numeric offsets. */
internal fun parseIsoInstantMs(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return runCatching { Instant.parse(value).toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        .getOrNull()
}

internal fun durationBetweenMs(startIso: String?, endIso: String?): Long? {
    val start = parseIsoInstantMs(startIso) ?: return null
    val end = parseIsoInstantMs(endIso) ?: return null
    return (end - start).coerceAtLeast(0L)
}

internal fun nowRfc3339(): String = DateTimeFormatter.ISO_INSTANT.format(
    Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS),
)

internal fun lifeCycleToStatus(value: String?): BroadcastStatus =
    when (value?.trim()?.lowercase(Locale.US)) {
        "live" -> BroadcastStatus.LIVE
        "upcoming" -> BroadcastStatus.UPCOMING
        "complete", "completed" -> BroadcastStatus.COMPLETE
        "error" -> BroadcastStatus.ERROR
        else -> BroadcastStatus.UNKNOWN
    }

internal fun resolutionFor(aspect: StreamAspect): String = when (aspect) {
    StreamAspect.LANDSCAPE -> "1080p"
    StreamAspect.PORTRAIT -> "1080p"
}

internal fun parseCount(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    return value.trim().replace(",", "").toLongOrNull()
}

private fun String?.toCountOrNull(): Long? = parseCount(this)

/** Compact display helper shared by future dashboard UI. */
internal fun compactCount(count: Long?): String {
    if (count == null || count < 0) return "—"
    return when {
        count < 1_000 -> count.toString()
        count < 1_000_000 -> formatCompact(count / 1_000.0, "K")
        count < 1_000_000_000 -> formatCompact(count / 1_000_000.0, "M")
        else -> formatCompact(count / 1_000_000_000.0, "B")
    }
}

private fun formatCompact(value: Double, suffix: String): String {
    val text = if (value >= 100) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.1f", value)
    }
    return text.removeSuffix(".0") + suffix
}

@Serializable
internal data class LedgerEntry(
    val broadcastId: String,
    val title: String,
    val startedAtIso: String? = null,
    val sceneId: String? = null,
    val streamId: String? = null,
)

@Serializable
private data class LedgerFile(val entries: List<LedgerEntry> = emptyList())

/**
 * Small on-device record of broadcasts VANTA created.
 *
 * It contains no secrets and exists only so view counts can be attributed to
 * VANTA-created broadcasts without pretending the YouTube APIs offer per-app
 * attribution.
 */
internal class BroadcastLedger(filesDir: File) {

    private val file = File(filesDir, "vanta_broadcast_ledger.json")
    private val tempFile = File(filesDir, "vanta_broadcast_ledger.tmp")
    private val lock = Any()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun entries(): List<LedgerEntry> = synchronized(lock) { read() }

    fun record(entry: LedgerEntry) {
        if (entry.broadcastId.isBlank()) return
        synchronized(lock) {
            val next = (read().filterNot { it.broadcastId == entry.broadcastId } + entry)
                .takeLast(MAX_ENTRIES)
            write(next)
        }
    }

    private fun read(): List<LedgerEntry> {
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(LedgerFile.serializer(), file.readText()).entries
        }.getOrDefault(emptyList())
    }

    private fun write(entries: List<LedgerEntry>) {
        runCatching {
            val text = json.encodeToString(LedgerFile.serializer(), LedgerFile(entries))
            FileOutputStream(tempFile).use { output ->
                output.write(text.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            replaceAtomically(tempFile, file)
        }
    }

    private fun replaceAtomically(temp: File, target: File) {
        try {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        const val MAX_ENTRIES = 200
    }
}
