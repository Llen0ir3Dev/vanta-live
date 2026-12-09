package com.vanta.live.widgets

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * Event bus for delivering stream events to widgets.
 *
 * Widgets subscribe to events via [subscribe] and receive a flow of events.
 * The runtime publishes events from the streaming/core layer.
 *
 * This is a simplified pub-sub; for high-frequency events (chat messages),
 * consider a channel-based approach to avoid backpressure issues.
 */
interface WidgetEventBus {

    /** Current stream status (live/offline/connecting). */
    val streamStatus: StateFlow<StreamStatus>

    /** Current stream metadata (title, category, etc.). */
    val streamMetadata: StateFlow<StreamMetadata?>

    /**
     * Subscribe to widget events.
     *
     * Returns a [ReceiveChannel] that receives events. The channel is
     * automatically closed when the widget is disposed.
     *
     * @param widgetId The widget's ID (for debugging/analytics).
     * @param capacity Channel buffer capacity. Default 64.
     */
    fun subscribe(widgetId: String, capacity: Int = 64): ReceiveChannel<WidgetEvent>

    /** Publish a stream event (called by the runtime/core). */
    fun publish(event: WidgetEvent)

    /** Update stream status (called by the runtime). */
    fun setStreamStatus(status: StreamStatus)

    /** Update stream metadata (called by the runtime). */
    fun setStreamMetadata(metadata: StreamMetadata?)
}

/**
 * All events a widget can receive.
 *
 * Use sealed interface for exhaustive when-matching in widget code.
 */
sealed interface WidgetEvent {
    /** New follower. */
    @Serializable
    data class Follower(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** New subscriber. */
    @Serializable
    data class Subscription(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val tier: SubTier = SubTier.TIER_1,
        val isGift: Boolean = false,
        val gifterName: String? = null,
        val months: Int = 1,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Re-subscription. */
    @Serializable
    data class ReSubscription(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val tier: SubTier = SubTier.TIER_1,
        val months: Int,
        val streakMonths: Int?,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Gift subscription. */
    @Serializable
    data class GiftSubscription(
        val gifterName: String,
        val gifterDisplayName: String,
        val tier: SubTier = SubTier.TIER_1,
        val count: Int,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Donation / tip / bits / cheers. */
    @Serializable
    data class Donation(
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val amount: Double,
        val currency: String = "USD",
        val message: String?,
        val type: DonationType = DonationType.DONATION,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Chat message. */
    @Serializable
    data class ChatMessage(
        val id: String,
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val message: String,
        val isMod: Boolean = false,
        val isSubscriber: Boolean = false,
        val isVip: Boolean = false,
        val badges: List<String> = emptyList(),
        val color: String? = null,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Stream went live. */
    @Serializable
    data class StreamStarted(
        val title: String,
        val category: String?,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Stream ended. */
    @Serializable
    data class StreamEnded(
        val durationSeconds: Long,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Stream metadata updated (title/category change). */
    @Serializable
    data class StreamMetadataUpdated(
        val title: String,
        val category: String?,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Host/raid received. */
    @Serializable
    data class HostReceived(
        val hostUsername: String,
        val hostDisplayName: String,
        val viewerCount: Int,
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent

    /** Custom event for widget-to-widget or app-to-widget communication. */
    @Serializable
    data class Custom(
        val type: String,
        val payload: String, // JSON
        val timestamp: Long = System.currentTimeMillis(),
    ) : WidgetEvent
}

/** Subscription tier. */
@Serializable
enum class SubTier {
    TIER_1, TIER_2, TIER_3, PRIME
}

/** Donation type. */
@Serializable
enum class DonationType {
    DONATION, BITS, CHEERS, SUPER_CHAT, STARS
}

/** Stream status. */
@Serializable
data class StreamStatus(
    val isLive: Boolean = false,
    val isConnecting: Boolean = false,
    val viewerCount: Int = 0,
    val startedAt: Long? = null,
)

/** Stream metadata. */
@Serializable
data class StreamMetadata(
    val title: String,
    val category: String?,
    val tags: List<String> = emptyList(),
    val isMature: Boolean = false,
    val language: String = "en",
)

/**
 * Default implementation of [WidgetEventBus] using Kotlin flows and channels.
 */
class DefaultWidgetEventBus : WidgetEventBus {

    private val _streamStatus = MutableStateFlow(StreamStatus())
    override val streamStatus: StateFlow<StreamStatus> = _streamStatus.asStateFlow()

    private val _streamMetadata = MutableStateFlow<StreamMetadata?>(null)
    override val streamMetadata: StateFlow<StreamMetadata?> = _streamMetadata.asStateFlow()

    private val subscribers = mutableMapOf<String, Channel<WidgetEvent>>()

    override fun subscribe(widgetId: String, capacity: Int = 64): ReceiveChannel<WidgetEvent> {
        val channel = Channel<WidgetEvent>(capacity)
        subscribers[widgetId] = channel
        return channel
    }

    override fun publish(event: WidgetEvent) {
        for (channel in subscribers.values) {
            // Non-blocking send; drop if buffer full (widget can't keep up)
            channel.trySend(event)
        }
    }

    override fun setStreamStatus(status: StreamStatus) {
        _streamStatus.value = status
    }

    override fun setStreamMetadata(metadata: StreamMetadata?) {
        _streamMetadata.value = metadata
    }

    /** Called when a widget is disposed. */
    fun unsubscribe(widgetId: String) {
        subscribers.remove(widgetId)?.close()
    }

    /** Close all subscriptions (shutdown). */
    fun shutdown() {
        for (channel in subscribers.values) {
            channel.close()
        }
        subscribers.clear()
    }
}