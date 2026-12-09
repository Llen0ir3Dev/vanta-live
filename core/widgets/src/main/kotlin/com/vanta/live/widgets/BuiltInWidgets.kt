package com.vanta.live.widgets

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawRoundRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.px
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Built-in widget factories.
 *
 * These are native Compose widgets that ship with the app. They don't
 * require a JS/WASM runtime and have direct access to the event bus
 * and capabilities (subject to manifest permissions).
 *
 * Each factory function returns a [WidgetInstance] implementation that
 * wraps a @Composable render function.
 */
object BuiltInWidgets {

    private val instanceCounter = AtomicInteger(0)

    /** Generate a unique instance ID. */
    private fun nextInstanceId(prefix: String): String {
        return "${prefix}_${instanceCounter.incrementAndGet()}"
    }

    // =========================================================================
    // ALERT BOX
    // =========================================================================

    /**
     * Creates an AlertBox widget instance.
     *
     * Shows animated alerts for followers, subs, donations, hosts, raids.
     * Supports custom templates, sounds, and animations.
     */
    fun createAlertBox(
        manifest: WidgetManifest,
        config: WidgetConfig,
        context: Context,
        eventBus: WidgetEventBus,
        scope: CoroutineScope,
    ): WidgetInstance {
        val instanceId = nextInstanceId("alertbox")
        val alertConfig = config.getConfig<AlertBoxConfig>()
        val alerts = remember { mutableStateOf<List<AlertItem>>(emptyList()) }

        return object : WidgetInstance {
            override val manifest = manifest
            override var config = config
            override val instanceId = instanceId
            override val isMounted = false
            override val capabilities = DefaultWidgetCapabilities(manifest.permissions, eventBus, instanceId, context)

            private var eventChannel: ReceiveChannel<WidgetEvent>? = null

            override fun onMount() {
                eventChannel = capabilities.events.subscribe()
                scope.launch {
                    eventChannel?.consumeEach { event ->
                        when (event) {
                            is WidgetEvent.Follower -> if (alertConfig.showFollowers) addAlert(event, AlertType.FOLLOWER)
                            is WidgetEvent.Subscription -> if (alertConfig.showSubscriptions) addAlert(event, AlertType.SUBSCRIPTION)
                            is WidgetEvent.ReSubscription -> if (alertConfig.showReSubscriptions) addAlert(event, AlertType.RE_SUBSCRIPTION)
                            is WidgetEvent.GiftSubscription -> if (alertConfig.showGiftSubs) addAlert(event, AlertType.GIFT_SUB)
                            is WidgetEvent.Donation -> if (alertConfig.showDonations && event.amount >= alertConfig.minDonationAmount) addAlert(event, AlertType.DONATION)
                            is WidgetEvent.HostReceived -> if (alertConfig.showHosts) addAlert(event, AlertType.HOST)
                            // Raid would be a separate event type
                        }
                    }
                }
            }

            override fun onUnmount() {
                eventChannel?.cancel()
            }

            override fun updateConfig(newConfig: WidgetConfig) {
                config = newConfig
            }

            private fun addAlert(event: WidgetEvent, type: AlertType) {
                val item = AlertItem(
                    id = "${System.currentTimeMillis()}_${Math.random()}",
                    type = type,
                    event = event,
                    timestamp = System.currentTimeMillis(),
                    config = alertConfig,
                )
                alerts.update { current ->
                    val updated = (current + item).take(alertConfig.maxConcurrent)
                    updated
                }
                // Auto-remove after display duration
                scope.launch {
                    kotlinx.coroutines.delay(alertConfig.displayDurationMs.toLong())
                    alerts.update { current -> current.filter { it.id != item.id } }
                }
            }
        }
    }

    /** Alert types. */
    private enum class AlertType {
        FOLLOWER, SUBSCRIPTION, RE_SUBSCRIPTION, GIFT_SUB, DONATION, HOST, RAID
    }

    /** Alert item with rendered content. */
    private data class AlertItem(
        val id: String,
        val type: AlertType,
        val event: WidgetEvent,
        val timestamp: Long,
        val config: AlertBoxConfig,
    ) {
        val title: String
            get() = when (type) {
                AlertType.FOLLOWER -> config.followerTemplate
                    .replace("{name}", (event as WidgetEvent.Follower).displayName)
                AlertType.SUBSCRIPTION -> config.subTemplate
                    .replace("{name}", (event as WidgetEvent.Subscription).displayName)
                    .replace("{tier}", (event as WidgetEvent.Subscription).tier.name)
                AlertType.RE_SUBSCRIPTION -> config.reSubTemplate
                    .replace("{name}", (event as WidgetEvent.ReSubscription).displayName)
                    .replace("{months}", (event as WidgetEvent.ReSubscription).months.toString())
                AlertType.GIFT_SUB -> config.giftSubTemplate
                    .replace("{gifter}", (event as WidgetEvent.GiftSubscription).gifterDisplayName)
                    .replace("{count}", (event as WidgetEvent.GiftSubscription).count.toString())
                    .replace("{tier}", (event as WidgetEvent.GiftSubscription).tier.name)
                AlertType.DONATION -> config.donationTemplate
                    .replace("{name}", (event as WidgetEvent.Donation).displayName)
                    .replace("{amount}", "${(event as WidgetEvent.Donation).amount} ${(event as WidgetEvent.Donation).currency}")
                AlertType.HOST -> config.hostTemplate
                    .replace("{name}", (event as WidgetEvent.HostReceived).hostDisplayName)
                    .replace("{viewers}", (event as WidgetEvent.HostReceived).viewerCount.toString())
                AlertType.RAID -> config.raidTemplate
                    .replace("{name}", "")
                    .replace("{viewers}", "")
            }

        val iconName: String
            get() = when (type) {
                AlertType.FOLLOWER -> "ic_follower"
                AlertType.SUBSCRIPTION, AlertType.RE_SUBSCRIPTION -> "ic_sub"
                AlertType.GIFT_SUB -> "ic_gift"
                AlertType.DONATION -> "ic_donation"
                AlertType.HOST, AlertType.RAID -> "ic_host"
            }
    }

    // =========================================================================
    // EVENT LIST
    // =========================================================================

    /**
     * Creates an EventList widget instance.
     *
     * Scrolling list of recent stream events (follows, subs, donations, etc.).
     */
    fun createEventList(
        manifest: WidgetManifest,
        config: WidgetConfig,
        context: Context,
        eventBus: WidgetEventBus,
        scope: CoroutineScope,
    ): WidgetInstance {
        val instanceId = nextInstanceId("eventlist")
        val eventConfig = config.getConfig<EventListConfig>()
        val events = remember { mutableStateOf<List<EventListItem>>(emptyList()) }

        return object : WidgetInstance {
            override val manifest = manifest
            override var config = config
            override val instanceId = instanceId
            override val isMounted = false
            override val capabilities = DefaultWidgetCapabilities(manifest.permissions, eventBus, instanceId, context)

            private var eventChannel: ReceiveChannel<WidgetEvent>? = null

            override fun onMount() {
                eventChannel = capabilities.events.subscribe()
                scope.launch {
                    eventChannel?.consumeEach { event ->
                        val shouldShow = when (event) {
                            is WidgetEvent.Follower -> eventConfig.showFollowers
                            is WidgetEvent.Subscription -> eventConfig.showSubscriptions
                            is WidgetEvent.ReSubscription -> eventConfig.showSubscriptions
                            is WidgetEvent.GiftSubscription -> eventConfig.showSubscriptions
                            is WidgetEvent.Donation -> eventConfig.showDonations
                            is WidgetEvent.HostReceived -> eventConfig.showHosts
                            is WidgetEvent.RaidReceived -> eventConfig.showRaids
                            is WidgetEvent.ChatMessage -> eventConfig.showChatMessages
                            else -> false
                        }
                        if (shouldShow) {
                            val item = EventListItem.fromEvent(event, eventConfig)
                            events.update { current ->
                                val updated = (current + item).take(eventConfig.maxEvents)
                                if (eventConfig.groupEvents) groupEvents(updated) else updated
                            }
                        }
                    }
                }
            }

            override fun onUnmount() {
                eventChannel?.cancel()
            }

            override fun updateConfig(newConfig: WidgetConfig) {
                config = newConfig
            }
        }
    }

    private data class EventListItem(
        val id: String,
        val type: String,
        val title: String,
        val subtitle: String?,
        val avatarUrl: String?,
        val timestamp: Long,
        val accentColor: String,
    ) {
        companion object {
            fun fromEvent(event: WidgetEvent, config: EventListConfig): EventListItem {
                return when (event) {
                    is WidgetEvent.Follower -> EventListItem(
                        id = "follow_${event.timestamp}",
                        type = "follow",
                        title = "${event.displayName} followed",
                        subtitle = null,
                        avatarUrl = event.avatarUrl,
                        timestamp = event.timestamp,
                        accentColor = "#FF22D3EE",
                    )
                    is WidgetEvent.Subscription -> EventListItem(
                        id = "sub_${event.timestamp}",
                        type = "sub",
                        title = "${event.displayName} subscribed (Tier ${event.tier.name})",
                        subtitle = if (event.isGift) "Gifted by ${event.gifterName}" else null,
                        avatarUrl = event.avatarUrl,
                        timestamp = event.timestamp,
                        accentColor = "#FFBB86FC",
                    )
                    is WidgetEvent.ReSubscription -> EventListItem(
                        id = "resub_${event.timestamp}",
                        type = "resub",
                        title = "${event.displayName} re-subscribed for ${event.months} months",
                        subtitle = event.streakMonths?.let { "Streak: $it months" },
                        avatarUrl = event.avatarUrl,
                        timestamp = event.timestamp,
                        accentColor = "#FFBB86FC",
                    )
                    is WidgetEvent.GiftSubscription -> EventListItem(
                        id = "giftsub_${event.timestamp}",
                        type = "giftsub",
                        title = "${event.gifterDisplayName} gifted ${event.count} Tier ${event.tier.name} subs",
                        subtitle = null,
                        avatarUrl = null,
                        timestamp = event.timestamp,
                        accentColor = "#FFBB86FC",
                    )
                    is WidgetEvent.Donation -> EventListItem(
                        id = "donation_${event.timestamp}",
                        type = "donation",
                        title = "${event.displayName} donated ${event.amount} ${event.currency}",
                        subtitle = event.message,
                        avatarUrl = event.avatarUrl,
                        timestamp = event.timestamp,
                        accentColor = "#FF00E676",
                    )
                    is WidgetEvent.HostReceived -> EventListItem(
                        id = "host_${event.timestamp}",
                        type = "host",
                        title = "${event.hostDisplayName} is hosting with ${event.viewerCount} viewers",
                        subtitle = null,
                        avatarUrl = null,
                        timestamp = event.timestamp,
                        accentColor = "#FFFFD600",
                    )
                    is WidgetEvent.RaidReceived -> EventListItem(
                        id = "raid_${event.timestamp}",
                        type = "raid",
                        title = "${event.hostDisplayName} is raiding with ${event.viewerCount} raiders",
                        subtitle = null,
                        avatarUrl = null,
                        timestamp = event.timestamp,
                        accentColor = "#FFFFD600",
                    )
                    is WidgetEvent.ChatMessage -> EventListItem(
                        id = "chat_${event.id}",
                        type = "chat",
                        title = event.displayName,
                        subtitle = event.message,
                        avatarUrl = event.avatarUrl,
                        timestamp = event.timestamp,
                        accentColor = event.color ?: "#FFFFFFFF",
                    )
                    else -> EventListItem(
                        id = "unknown_${System.currentTimeMillis()}",
                        type = "unknown",
                        title = "Unknown event",
                        subtitle = null,
                        avatarUrl = null,
                        timestamp = System.currentTimeMillis(),
                        accentColor = "#FFFFFFFF",
                    )
                }
            }
        }
    }

    private fun groupEvents(events: List<EventListItem>): List<EventListItem> {
        // Simple grouping: combine consecutive same-type events from same user
        // Full implementation would use a window-based approach
        return events
    }

    // =========================================================================
    // CHAT OVERLAY
    // =========================================================================

    /**
     * Creates a ChatOverlay widget instance.
     *
     * Floating chat messages with avatars, badges, and animated entrance/exit.
     */
    fun createChatOverlay(
        manifest: WidgetManifest,
        config: WidgetConfig,
        context: Context,
        eventBus: WidgetEventBus,
        scope: CoroutineScope,
    ): WidgetInstance {
        val instanceId = nextInstanceId("chatoverlay")
        val chatConfig = config.getConfig<ChatOverlayConfig>()
        val messages = remember { mutableStateOf<List<ChatMessageItem>>(emptyList()) }

        return object : WidgetInstance {
            override val manifest = manifest
            override var config = config
            override val instanceId = instanceId
            override val isMounted = false
            override val capabilities = DefaultWidgetCapabilities(manifest.permissions, eventBus, instanceId, context)

            private var eventChannel: ReceiveChannel<WidgetEvent>? = null

            override fun onMount() {
                eventChannel = capabilities.events.subscribe()
                scope.launch {
                    eventChannel?.consumeEach { event ->
                        if (event is WidgetEvent.ChatMessage) {
                            // Filtering
                            if (chatConfig.hideCommands && event.message.startsWith("!")) return@consumeEach
                            if (chatConfig.blockWords.any { event.message.contains(it, ignoreCase = true) }) return@consumeEach
                            if (chatConfig.requireFollower && !event.isSubscriber && !event.isMod) return@consumeEach // simplified
                            if (chatConfig.requireSubscriber && !event.isSubscriber) return@consumeEach

                            val item = ChatMessageItem.fromEvent(event, chatConfig)
                            messages.update { current ->
                                val updated = (current + item).take(chatConfig.maxMessages)
                                updated
                            }
                            // Auto-remove after lifetime
                            if (chatConfig.messageLifetimeMs > 0) {
                                scope.launch {
                                    kotlinx.coroutines.delay(chatConfig.messageLifetimeMs.toLong())
                                    messages.update { current -> current.filter { it.id != item.id } }
                                }
                            }
                        }
                    }
                }
            }

            override fun onUnmount() {
                eventChannel?.cancel()
            }

            override fun updateConfig(newConfig: WidgetConfig) {
                config = newConfig
            }
        }
    }

    private data class ChatMessageItem(
        val id: String,
        val username: String,
        val displayName: String,
        val message: String,
        val avatarUrl: String?,
        val isMod: Boolean,
        val isSubscriber: Boolean,
        val isVip: Boolean,
        val badges: List<String>,
        val color: String?,
        val timestamp: Long,
        val config: ChatOverlayConfig,
    ) {
        companion object {
            fun fromEvent(event: WidgetEvent.ChatMessage, config: ChatOverlayConfig): ChatMessageItem {
                return ChatMessageItem(
                    id = event.id,
                    username = event.username,
                    displayName = event.displayName,
                    message = event.message,
                    avatarUrl = event.avatarUrl,
                    isMod = event.isMod,
                    isSubscriber = event.isSubscriber,
                    isVip = event.isVip,
                    badges = event.badges,
                    color = event.color,
                    timestamp = event.timestamp,
                    config = config,
                )
            }
        }
    }

    // =========================================================================
    // GOAL BAR
    // =========================================================================

    /**
     * Creates a GoalBar widget instance.
     *
     * Progress bar for donation/sub goals with milestones and animations.
     */
    fun createGoalBar(
        manifest: WidgetManifest,
        config: WidgetConfig,
        context: Context,
        eventBus: WidgetEventBus,
        scope: CoroutineScope,
    ): WidgetInstance {
        val instanceId = nextInstanceId("goalbar")
        val goalConfig = config.getConfig<GoalBarConfig>()

        return object : WidgetInstance {
            override val manifest = manifest
            override var config = config
            override val instanceId = instanceId
            override val isMounted = false
            override val capabilities = DefaultWidgetCapabilities(manifest.permissions, eventBus, instanceId, context)

            private var eventChannel: ReceiveChannel<WidgetEvent>? = null
            var currentAmount by remember { mutableStateOf(goalConfig.currentAmount) }

            override fun onMount() {
                eventChannel = capabilities.events.subscribe()
                scope.launch {
                    eventChannel?.consumeEach { event ->
                        when (event) {
                            is WidgetEvent.Donation -> {
                                currentAmount += event.amount
                            }
                            is WidgetEvent.Subscription, is WidgetEvent.ReSubscription -> {
                                // Estimate sub value (Tier 1 = $5, Tier 2 = $10, Tier 3 = $25)
                                val value = when (event.tier) {
                                    SubTier.TIER_1 -> 5.0
                                    SubTier.TIER_2 -> 10.0
                                    SubTier.TIER_3 -> 25.0
                                    SubTier.PRIME -> 2.5
                                }
                                currentAmount += value * (if (event is WidgetEvent.GiftSubscription) event.count else 1)
                            }
                            is WidgetEvent.GiftSubscription -> {
                                val value = when (event.tier) {
                                    SubTier.TIER_1 -> 5.0
                                    SubTier.TIER_2 -> 10.0
                                    SubTier.TIER_3 -> 25.0
                                    SubTier.PRIME -> 2.5
                                }
                                currentAmount += value * event.count
                            }
                            is WidgetEvent.Donation -> {
                                if (event.type == DonationType.BITS || event.type == DonationType.CHEERS) {
                                    // Bits: 1 bit = $0.01
                                    currentAmount += event.amount * 0.01
                                }
                            }
                        }
                    }
                }
            }

            override fun onUnmount() {
                eventChannel?.cancel()
            }

            override fun updateConfig(newConfig: WidgetConfig) {
                config = newConfig
                val newGoalConfig = newConfig.getConfig<GoalBarConfig>()
                currentAmount = newGoalConfig.currentAmount
            }

            val progress: Float
                get() = (currentAmount / config.getConfig<GoalBarConfig>().goalAmount).coerceIn(0f, 1f)

            val percentage: Int
                get() = (progress * 100).toInt()
        }
    }

    // =========================================================================
    // STREAM LABELS
    // =========================================================================

    /**
     * Creates a StreamLabels widget instance.
     *
     * Text labels showing latest events and session stats. Used for OBS overlay.
     */
    fun createStreamLabels(
        manifest: WidgetManifest,
        config: WidgetConfig,
        context: Context,
        eventBus: WidgetEventBus,
        scope: CoroutineScope,
    ): WidgetInstance {
        val instanceId = nextInstanceId("streamlabels")
        val labelConfig = config.getConfig<StreamLabelsConfig>()

        var latestFollower: String? by remember { mutableStateOf(null) }
        var latestSubscriber: String? by remember { mutableStateOf(null) }
        var latestDonation: String? by remember { mutableStateOf(null) }
        var latestCheer: String? by remember { mutableStateOf(null) }
        var latestHost: String? by remember { mutableStateOf(null) }
        var latestRaid: String? by remember { mutableStateOf(null) }
        var sessionFollows = remember { mutableStateOf(0) }
        var sessionSubs = remember { mutableStateOf(0) }
        var sessionDonations = remember { mutableStateOf(0.0) }
        var sessionBits = remember { mutableStateOf(0) }

        return object : WidgetInstance {
            override val manifest = manifest
            override var config = config
            override val instanceId = instanceId
            override val isMounted = false
            override val capabilities = DefaultWidgetCapabilities(manifest.permissions, eventBus, instanceId, context)

            private var eventChannel: ReceiveChannel<WidgetEvent>? = null

            override fun onMount() {
                eventChannel = capabilities.events.subscribe()
                scope.launch {
                    eventChannel?.consumeEach { event ->
                        when (event) {
                            is WidgetEvent.Follower -> {
                                if (config.getConfig<StreamLabelsConfig>().showLatestFollower) {
                                    latestFollower = config.getConfig<StreamLabelsConfig>().followerTemplate
                                        .replace("{name}", event.displayName)
                                }
                                sessionFollows.value++
                            }
                            is WidgetEvent.Subscription -> {
                                if (config.getConfig<StreamLabelsConfig>().showLatestSubscriber) {
                                    latestSubscriber = config.getConfig<StreamLabelsConfig>().subscriberTemplate
                                        .replace("{name}", event.displayName)
                                        .replace("{tier}", event.tier.name)
                                }
                                sessionSubs.value++
                            }
                            is WidgetEvent.ReSubscription -> {
                                if (config.getConfig<StreamLabelsConfig>().showLatestSubscriber) {
                                    latestSubscriber = config.getConfig<StreamLabelsConfig>().subscriberTemplate
                                        .replace("{name}", event.displayName)
                                        .replace("{tier}", event.tier.name)
                                }
                                sessionSubs.value++
                            }
                            is WidgetEvent.GiftSubscription -> {
                                sessionSubs.value += event.count
                            }
                            is WidgetEvent.Donation -> {
                                if (event.type == DonationType.DONATION) {
                                    if (config.getConfig<StreamLabelsConfig>().showLatestDonation) {
                                        latestDonation = config.getConfig<StreamLabelsConfig>().donationTemplate
                                            .replace("{name}", event.displayName)
                                            .replace("{amount}", "${event.amount} ${event.currency}")
                                    }
                                    sessionDonations.value += event.amount
                                } else {
                                    if (config.getConfig<StreamLabelsConfig>().showLatestCheer) {
                                        latestCheer = config.getConfig<StreamLabelsConfig>().cheerTemplate
                                            .replace("{name}", event.displayName)
                                            .replace("{bits}", event.amount.toInt().toString())
                                    }
                                    sessionBits.value += event.amount.toInt()
                                }
                            }
                            is WidgetEvent.HostReceived -> {
                                if (config.getConfig<StreamLabelsConfig>().showLatestHost) {
                                    latestHost = config.getConfig<StreamLabelsConfig>().hostTemplate
                                        .replace("{name}", event.hostDisplayName)
                                        .replace("{viewers}", event.viewerCount.toString())
                                }
                            }
                            is WidgetEvent.RaidReceived -> {
                                if (config.getConfig<StreamLabelsConfig>().showLatestRaid) {
                                    latestRaid = config.getConfig<StreamLabelsConfig>().raidTemplate
                                        .replace("{name}", event.hostDisplayName)
                                        .replace("{viewers}", event.viewerCount.toString())
                                }
                            }
                        }
                    }
                }
            }

            override fun onUnmount() {
                eventChannel?.cancel()
            }

            override fun updateConfig(newConfig: WidgetConfig) {
                config = newConfig
            }
        }
    }
}

/**
 * Render functions for built-in widgets.
 *
 * These are the actual @Composable UI implementations. They're separate
 * from the instance logic to keep the runtime clean.
 */
object BuiltInWidgetRenderers {

    @Composable
    fun AlertBox(instance: WidgetInstance, config: WidgetConfig) {
        val alertInstance = instance as? AlertBoxInstance ?: return
        val alerts = alertInstance.alerts
        val alertConfig = config.getConfig<AlertBoxConfig>()

        Column(
            modifier = android.graphics.RectF().apply { }.toModifier()
                .fillMaxSize()
                .padding(alertConfig.padding.dp),
            verticalArrangement = if (alertConfig.layoutDirection == AlertLayoutDirection.BOTTOM_TO_TOP)
                Arrangement.Bottom else Arrangement.Top,
        ) {
            alerts.value.forEach { alert ->
                AlertItemView(alert, alertConfig)
            }
        }
    }

    @Composable
    private fun AlertItemView(alert: BuiltInWidgets.AlertItem, config: AlertBoxConfig) {
        val backgroundColor = android.graphics.Color.parseColor(config.backgroundColor)
        val textColor = android.graphics.Color.parseColor(config.textColor)
        val accentColor = android.graphics.Color.parseColor(config.accentColor)

        Box(
            modifier = androidx.compose.foundation.layout.fillMaxWidth()
                .padding(bottom = config.spacing.dp)
                .background(
                    color = backgroundColor,
                    shape = RoundedCornerShape(config.borderRadius.dp),
                )
                .padding(config.padding.dp)
                .clip(RoundedCornerShape(config.borderRadius.dp)),
        ) {
            Row(
                modifier = androidx.compose.foundation.layout.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(config.spacing.dp),
            ) {
                if (config.showIcon) {
                    // Icon placeholder
                    Box(
                        modifier = androidx.compose.foundation.layout.size(config.avatarSize.dp)
                            .background(accentColor, RoundedCornerShape(8.dp))
                    )
                }
                if (config.showAvatar && alert.event is WidgetEvent.Follower || alert.event is WidgetEvent.Subscription || alert.event is WidgetEvent.Donation) {
                    // Avatar placeholder
                    Box(
                        modifier = androidx.compose.foundation.layout.size(config.avatarSize.dp)
                            .background(Color.Gray, RoundedCornerShape(8.dp))
                    )
                }
                Column {
                    Text(
                        text = alert.title,
                        color = textColor,
                        fontSize = config.fontSize.sp,
                        fontFamily = FontFamily(config.fontFamily),
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (alert.event is WidgetEvent.Donation && (alert.event as WidgetEvent.Donation).message != null) {
                        Text(
                            text = (alert.event as WidgetEvent.Donation).message!!,
                            color = textColor.copy(alpha = 0.7f),
                            fontSize = (config.fontSize * 0.85f).sp,
                            fontFamily = FontFamily(config.fontFamily),
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun EventList(instance: WidgetInstance, config: WidgetConfig) {
        val eventConfig = config.getConfig<EventListConfig>()
        // Implementation would use LazyColumn for performance
        Box(
            modifier = androidx.compose.foundation.layout.fillMaxSize()
                .background(android.graphics.Color.parseColor(eventConfig.backgroundColor), RoundedCornerShape(12.dp))
                .padding(eventConfig.padding.dp)
        ) {
            Text(
                text = "Event List - ${eventConfig.maxEvents} max",
                color = android.graphics.Color.parseColor(eventConfig.textColor),
                fontSize = eventConfig.fontSize.sp,
            )
        }
    }

    @Composable
    fun ChatOverlay(instance: WidgetInstance, config: WidgetConfig) {
        val chatConfig = config.getConfig<ChatOverlayConfig>()
        Box(
            modifier = androidx.compose.foundation.layout.fillMaxSize()
                .background(android.graphics.Color.parseColor(chatConfig.backgroundColor), RoundedCornerShape(chatConfig.borderRadius.dp))
                .padding(chatConfig.padding.dp)
        ) {
            Text(
                text = "Chat Overlay",
                color = android.graphics.Color.parseColor(chatConfig.textColor),
                fontSize = chatConfig.fontSize.sp,
            )
        }
    }

    @Composable
    fun GoalBar(instance: WidgetInstance, config: WidgetConfig) {
        val goalConfig = config.getConfig<GoalBarConfig>()
        val goalInstance = instance as? GoalBarInstance ?: return
        val progress = goalInstance.progress
        val percentage = goalInstance.percentage

        val backgroundColor = android.graphics.Color.parseColor(goalConfig.backgroundColor)
        val fillColor = android.graphics.Color.parseColor(goalConfig.fillColor)
        val textColor = android.graphics.Color.parseColor(goalConfig.textColor)
        val titleColor = android.graphics.Color.parseColor(goalConfig.titleColor)

        Box(
            modifier = androidx.compose.foundation.layout.fillMaxWidth()
                .height(goalConfig.height.dp)
                .background(backgroundColor, RoundedCornerShape(goalConfig.borderRadius.dp))
                .clip(RoundedCornerShape(goalConfig.borderRadius.dp))
                .padding(goalConfig.padding.dp),
        ) {
            Column(
                modifier = androidx.compose.foundation.layout.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (goalConfig.showAmount || goalConfig.showPercentage) {
                    Row(
                        modifier = androidx.compose.foundation.layout.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (goalConfig.showAmount) {
                            Text(
                                text = "${goalConfig.title}: ${goalInstance.currentAmount}/${goalConfig.goalAmount} ${goalConfig.currency}",
                                color = titleColor,
                                fontSize = goalConfig.titleFontSize.sp,
                            )
                        }
                        if (goalConfig.showPercentage) {
                            Text(
                                text = "$percentage%",
                                color = textColor,
                                fontSize = goalConfig.fontSize.sp,
                            )
                        }
                    }
                }
                // Progress bar
                Box(
                    modifier = androidx.compose.foundation.layout.fillMaxWidth()
                        .height(goalConfig.height.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = androidx.compose.foundation.layout
                            .fillMaxWidth()
                            .width(progress)
                            .background(fillColor, RoundedCornerShape(goalConfig.borderRadius.dp)),
                    )
                }
            }
        }
    }

    @Composable
    fun StreamLabels(instance: WidgetInstance, config: WidgetConfig) {
        val labelConfig = config.getConfig<StreamLabelsConfig>()
        val labelInstance = instance as? StreamLabelsInstance ?: return

        val textColor = android.graphics.Color.parseColor(labelConfig.textColor)
        val labelColor = android.graphics.Color.parseColor(labelConfig.labelColor)
        val valueColor = android.graphics.Color.parseColor(labelConfig.valueColor)

        Column(
            modifier = androidx.compose.foundation.layout.fillMaxSize()
                .padding(labelConfig.padding.dp),
            verticalArrangement = Arrangement.spacedBy(labelConfig.lineSpacing.dp),
            horizontalAlignment = when (labelConfig.alignment) {
                LabelAlignment.LEFT -> Alignment.Start
                LabelAlignment.CENTER -> Alignment.CenterHorizontally
                LabelAlignment.RIGHT -> Alignment.End
            },
        ) {
            if (labelConfig.showLatestFollower && labelInstance.latestFollower != null) {
                LabelRow("Latest Follower", labelInstance.latestFollower!!, labelColor, valueColor, labelConfig)
            }
            if (labelConfig.showLatestSubscriber && labelInstance.latestSubscriber != null) {
                LabelRow("Latest Sub", labelInstance.latestSubscriber!!, labelColor, valueColor, labelConfig)
            }
            if (labelConfig.showLatestDonation && labelInstance.latestDonation != null) {
                LabelRow("Latest Donation", labelInstance.latestDonation!!, labelColor, valueColor, labelConfig)
            }
            if (labelConfig.showLatestCheer && labelInstance.latestCheer != null) {
                LabelRow("Latest Cheer", labelInstance.latestCheer!!, labelColor, valueColor, labelConfig)
            }
            if (labelConfig.showLatestHost && labelInstance.latestHost != null) {
                LabelRow("Latest Host", labelInstance.latestHost!!, labelColor, valueColor, labelConfig)
            }
            if (labelConfig.showLatestRaid && labelInstance.latestRaid != null) {
                LabelRow("Latest Raid", labelInstance.latestRaid!!, labelColor, valueColor, labelConfig)
            }
            if (labelConfig.showSessionStats) {
                LabelRow("Followers", labelInstance.sessionFollows.toString(), labelColor, valueColor, labelConfig)
                LabelRow("Subscribers", labelInstance.sessionSubs.toString(), labelColor, valueColor, labelConfig)
                LabelRow("Donations", "${labelInstance.sessionDonations} ${labelConfig.currency}", labelColor, valueColor, labelConfig)
                LabelRow("Bits", labelInstance.sessionBits.toString(), labelColor, valueColor, labelConfig)
            }
        }
    }

    @Composable
    private fun LabelRow(label: String, value: String, labelColor: Int, valueColor: Int, config: StreamLabelsConfig) {
        Row(
            modifier = androidx.compose.foundation.layout.fillMaxWidth(),
            horizontalArrangement = when (config.alignment) {
                LabelAlignment.LEFT -> Arrangement.spacedBy(8.dp)
                LabelAlignment.CENTER -> Arrangement.spacedBy(8.dp)
                LabelAlignment.RIGHT -> Arrangement.spacedBy(8.dp)
            },
        ) {
            Text(
                text = "$label: ",
                color = labelColor,
                fontSize = config.labelFontSize.sp,
                fontFamily = FontFamily(config.fontFamily),
            )
            Text(
                text = value,
                color = valueColor,
                fontSize = config.fontSize.sp,
                fontFamily = FontFamily(config.fontFamily),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// Type aliases for renderer access
private interface AlertBoxInstance : WidgetInstance {
    val alerts: kotlinx.coroutines.flow.MutableStateFlow<List<BuiltInWidgets.AlertItem>>
}
private interface GoalBarInstance : WidgetInstance {
    var currentAmount: Double
    val progress: Float
    val percentage: Int
}
private interface StreamLabelsInstance : WidgetInstance {
    var latestFollower: String?
    var latestSubscriber: String?
    var latestDonation: String?
    var latestCheer: String?
    var latestHost: String?
    var latestRaid: String?
    var sessionFollows: Int
    var sessionSubs: Int
    var sessionDonations: Double
    var sessionBits: Int
}