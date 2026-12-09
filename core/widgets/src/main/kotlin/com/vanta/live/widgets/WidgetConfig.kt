package com.vanta.live.widgets

import kotlinx.serialization.Serializable

/**
 * Base configuration for all widgets.
 *
 * Every widget config must include [enabled] and [transform] for positioning.
 * Per-widget configs extend this with their specific properties.
 */
@Serializable
data class WidgetConfig(
    /** Whether this widget instance is enabled. */
    val enabled: Boolean = true,

    /** Position and size in normalized coordinates (0-1). */
    val transform: WidgetTransform = WidgetTransform(),

    /** Z-index for layering (higher = on top). */
    val zIndex: Int = 0,

    /** Widget-specific configuration (serialized as JSON). */
    val properties: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap(),
)

/**
 * Normalized transform for widget positioning.
 *
 * All values are 0-1 relative to the canvas size. This matches the
 * [SourceTransform] pattern in the model module.
 */
@Serializable
data class WidgetTransform(
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 1f,
    val height: Float = 1f,
    val rotation: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val anchorX: Float = 0f,
    val anchorY: Float = 0f,
) {
    /** Create a transform from pixel values given canvas size. */
    companion object {
        fun fromPixels(
            x: Float, y: Float, width: Float, height: Float,
            canvasWidth: Float, canvasHeight: Float,
        ): WidgetTransform {
            return WidgetTransform(
                x = x / canvasWidth,
                y = y / canvasHeight,
                width = width / canvasWidth,
                height = height / canvasHeight,
            )
        }
    }

    /** Convert to pixel rect given canvas size. */
    fun toPixelRect(canvasWidth: Float, canvasHeight: Float) = android.graphics.RectF(
        left = x * canvasWidth,
        top = y * canvasHeight,
        right = (x + width) * canvasWidth,
        bottom = (y + height) * canvasHeight,
    )
}

/** --- Per-widget configurations --- */

/** AlertBox widget configuration. */
@Serializable
data class AlertBoxConfig(
    /** Base widget config. */
    val base: WidgetConfig = WidgetConfig(),

    /** Alert types to show. */
    val showFollowers: Boolean = true,
    val showSubscriptions: Boolean = true,
    val showReSubscriptions: Boolean = true,
    val showGiftSubs: Boolean = true,
    val showDonations: Boolean = true,
    val showHosts: Boolean = true,
    val showRaids: Boolean = true,

    /** Minimum donation amount to trigger alert. */
    val minDonationAmount: Double = 1.0,

    /** Alert display duration (ms). */
    val displayDurationMs: Int = 5000,

    /** Maximum concurrent alerts. */
    val maxConcurrent: Int = 3,

    /** Animation style. */
    val animation: AlertAnimation = AlertAnimation.SLIDE,

    /** Sound settings. */
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.8f,
    val customSoundUrl: String? = null,

    /** Layout direction. */
    val layoutDirection: AlertLayoutDirection = AlertLayoutDirection.TOP_TO_BOTTOM,

    /** Filter by username (regex). */
    val usernameFilter: String? = null,

    /** Custom message templates (use {username}, {amount}, etc.). */
    val followerTemplate: String = "{name} followed!",
    val subTemplate: String = "{name} subscribed at Tier {tier}!",
    val reSubTemplate: String = "{name} re-subscribed for {months} months!",
    val giftSubTemplate: String = "{gifter} gifted {count} Tier {tier} subs!",
    val donationTemplate: String = "{name} donated {amount}!",
    val hostTemplate: String = "{name} is hosting with {viewers} viewers!",
    val raidTemplate: String = "{name} is raiding with {viewers} raiders!",

    /** Styling. */
    val backgroundColor: String = "#CC1A1A2E",
    val textColor: String = "#FFFFFFFF",
    val accentColor: String = "#FF22D3EE",
    val fontFamily: String = "sans-serif",
    val fontSize: Float = 18f,
    val borderRadius: Float = 12f,
    val padding: Float = 16f,
    val spacing: Float = 12f,

    /** Image/icon settings. */
    val showAvatar: Boolean = true,
    val avatarSize: Float = 48f,
    val showIcon: Boolean = true,
    val customIcons: Map<String, String> = emptyMap(), // alertType -> image URL
)

/** Alert animation style. */
@Serializable
enum class AlertAnimation {
    NONE, FADE, SLIDE, SCALE, BOUNCE, SHAKE
}

/** Alert layout direction. */
@Serializable
enum class AlertLayoutDirection {
    TOP_TO_BOTTOM, BOTTOM_TO_TOP, LEFT_TO_RIGHT, RIGHT_TO_LEFT
}

/** EventList widget configuration. */
@Serializable
data class EventListConfig(
    val base: WidgetConfig = WidgetConfig(),

    /** Event types to show. */
    val showFollowers: Boolean = true,
    val showSubscriptions: Boolean = true,
    val showDonations: Boolean = true,
    val showHosts: Boolean = true,
    val showRaids: Boolean = true,
    val showChatMessages: Boolean = false,

    /** Maximum events to keep in history. */
    val maxEvents: Int = 50,

    /** Auto-scroll to newest. */
    val autoScroll: Boolean = true,

    /** Group similar events (e.g., multiple follows). */
    val groupEvents: Boolean = false,
    val groupWindowMs: Int = 5000,

    /** Styling. */
    val backgroundColor: String = "#CC141426",
    val textColor: String = "#FFFFFFFF",
    val accentColor: String = "#FF22D3EE",
    val fontFamily: String = "sans-serif",
    val fontSize: Float = 14f,
    val itemSpacing: Float = 8f,
    val padding: Float = 12f,
    val showAvatars: Boolean = true,
    val avatarSize: Float = 32f,
    val showTimestamps: Boolean = true,
    val timestampFormat: String = "HH:mm:ss",

    /** Filter. */
    val usernameFilter: String? = null,
    val minDonationAmount: Double = 0.0,
)

/** ChatOverlay widget configuration. */
@Serializable
data class ChatOverlayConfig(
    val base: WidgetConfig = WidgetConfig(),

    /** Message display settings. */
    val maxMessages: Int = 100,
    val messageLifetimeMs: Int = 30000, // 0 = never expire
    val showTimestamps: Boolean = false,
    val timestampFormat: String = "HH:mm",

    /** Filtering. */
    val hideCommands: Boolean = true, // messages starting with !
    val blockWords: List<String> = emptyList(),
    val requireFollower: Boolean = false,
    val requireSubscriber: Boolean = false,

    /** Styling. */
    val backgroundColor: String = "#99000000",
    val textColor: String = "#FFFFFFFF",
    val usernameColor: String = "#FF22D3EE",
    val modColor: String = "#FF00E676",
    val subscriberColor: String = "#FFBB86FC",
    val vipColor: String = "#FFFFD600",
    val fontFamily: String = "sans-serif",
    val fontSize: Float = 16f,
    val lineSpacing: Float = 4f,
    val padding: Float = 12f,
    val messageSpacing: Float = 8f,
    val borderRadius: Float = 16f,

    /** Animation. */
    val animationDurationMs: Int = 300,
    val fadeOutDurationMs: Int = 500,

    /** Layout. */
    val alignment: ChatAlignment = ChatAlignment.BOTTOM_LEFT,
    val maxWidthPercent: Float = 0.8,
    val showAvatars: Boolean = true,
    val avatarSize: Float = 28f,
    val showBadges: Boolean = true,
)

/** Chat alignment. */
@Serializable
enum class ChatAlignment {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER
}

/** GoalBar widget configuration. */
@Serializable
data class GoalBarConfig(
    val base: WidgetConfig = WidgetConfig(),

    /** Goal settings. */
    val title: String = "Goal",
    val goalAmount: Double = 100.0,
    val currentAmount: Double = 0.0,
    val currency: String = "USD",
    val showPercentage: Boolean = true,
    val showAmount: Boolean = true,

    /** Visual style. */
    val barStyle: GoalBarStyle = GoalBarStyle.FILL,
    val backgroundColor: String = "#CC1A1A2E",
    val fillColor: String = "#FF22D3EE",
    val textColor: String = "#FFFFFFFF",
    val titleColor: String = "#FF22D3EE",
    val fontFamily: String = "sans-serif",
    val fontSize: Float = 16f,
    val titleFontSize: Float = 18f,
    val borderRadius: Float = 8f,
    val height: Float = 24f,
    val padding: Float = 12f,
    val showBorder: Boolean = false,
    val borderColor: String = "#FF22D3EE",
    val borderWidth: Float = 2f,

    /** Animation. */
    val animateChanges: Boolean = true,
    val animationDurationMs: Int = 500,

    /** Milestones (optional). */
    val milestones: List<GoalMilestone> = emptyList(),
)

/** Goal bar visual style. */
@Serializable
enum class GoalBarStyle {
    FILL, SEGMENTED, CIRCULAR
}

/** Goal milestone. */
@Serializable
data class GoalMilestone(
    val amount: Double,
    val label: String,
    val color: String? = null,
)

/** StreamLabels widget configuration. */
@Serializable
data class StreamLabelsConfig(
    val base: WidgetConfig = WidgetConfig(),

    /** Which labels to show. */
    val showLatestFollower: Boolean = true,
    val showLatestSubscriber: Boolean = true,
    val showLatestDonation: Boolean = true,
    val showLatestCheer: Boolean = true,
    val showLatestHost: Boolean = true,
    val showLatestRaid: Boolean = true,
    val showSessionStats: Boolean = true, // total follows, subs, donations this session

    /** Label templates. */
    val followerTemplate: String = "Latest Follower: {name}",
    val subscriberTemplate: String = "Latest Sub: {name} (Tier {tier})",
    val donationTemplate: String = "Latest Donation: {name} - {amount}",
    val cheerTemplate: String = "Latest Cheer: {name} - {bits} bits",
    val hostTemplate: String = "Hosted by: {name} ({viewers})",
    val raidTemplate: String = "Raided by: {name} ({viewers})",

    /** Session stats templates. */
    val totalFollowersTemplate: String = "Followers: {count}",
    val totalSubscribersTemplate: String = "Subscribers: {count}",
    val totalDonationsTemplate: String = "Donations: {amount} {currency}",
    val totalBitsTemplate: String = "Bits: {count}",

    /** Styling. */
    val backgroundColor: String = "#00000000", // transparent by default
    val textColor: String = "#FFFFFFFF",
    val labelColor: String = "#FF22D3EE",
    val valueColor: String = "#FFFFFFFF",
    val fontFamily: String = "sans-serif",
    val fontSize: Float = 16f,
    val labelFontSize: Float = 14f,
    val lineSpacing: Float = 8f,
    val padding: Float = 12f,
    val alignment: LabelAlignment = LabelAlignment.LEFT,

    /** Scroll behavior for long lists. */
    val scrollEnabled: Boolean = false,
    val scrollSpeed: Float = 30f, // pixels per second
)

/** Label alignment. */
@Serializable
enum class LabelAlignment {
    LEFT, CENTER, RIGHT
}

/** Extension to get typed properties from base config. */
inline fun <reified T : Any> WidgetConfig.getConfig(): T {
    @Suppress("UNCHECKED_CAST")
    return kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
    }.decodeFromJsonElement(properties["config"]!!.jsonObject)
}

/** Helper to create a WidgetConfig with typed properties. */
fun <T : Any> widgetConfig(
    base: WidgetConfig = WidgetConfig(),
    config: T,
): WidgetConfig {
    val json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
    }.encodeToJsonElement(config)
    return base.copy(properties = base.properties + ("config" to json))
}