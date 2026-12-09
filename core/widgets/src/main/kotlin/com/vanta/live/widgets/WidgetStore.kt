package com.vanta.live.widgets

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Persists enabled widgets and their configurations to JSON.
 *
 * Similar to [ProjectStore], this uses a simple JSON file with atomic writes
 * and debounced saves. Each widget instance gets a stable ID and its config
 * is stored alongside the widget ID.
 */
class WidgetStore(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val widgetFile = File(appContext.filesDir, "vanta_widgets.json")
    private val corruptFile = File(appContext.filesDir, "vanta_widgets.corrupt.json")
    private val writeLock = Any()
    private val dirty = AtomicBoolean(false)

    private val _widgets = MutableStateFlow(load())
    val widgets: StateFlow<WidgetStoreData> = _widgets.asStateFlow()

    @Volatile
    private var saveJob: Job? = null

    /**
     * Update the widget store with a transform function.
     */
    fun update(transform: (WidgetStoreData) -> WidgetStoreData) {
        _widgets.update { current -> transform(current) }
        dirty.set(true)
        scheduleSave()
    }

    /**
     * Flush pending writes immediately (call when app backgrounds).
     */
    fun flush() {
        saveJob?.cancel()
        saveJob = null
        persist()
    }

    /** Enable a widget with the given config. */
    fun enableWidget(widgetId: String, config: WidgetConfig) {
        update { current ->
            val instanceId = "${widgetId}_${System.currentTimeMillis()}"
            val entry = WidgetEntry(
                instanceId = instanceId,
                widgetId = widgetId,
                config = config.copy(enabled = true),
                order = current.entries.size,
            )
            current.copy(entries = current.entries + entry)
        }
    }

    /** Disable a widget instance. */
    fun disableWidget(instanceId: String) {
        update { current ->
            current.copy(
                entries = current.entries.map { entry ->
                    if (entry.instanceId == instanceId) entry.copy(config = entry.config.copy(enabled = false)) else entry
                }.filter { it.config.enabled }
            )
        }
    }

    /** Update a widget instance's config. */
    fun updateWidgetConfig(instanceId: String, config: WidgetConfig) {
        update { current ->
            current.copy(
                entries = current.entries.map { entry ->
                    if (entry.instanceId == instanceId) entry.copy(config = config) else entry
                }
            )
        }
    }

    /** Reorder widget instances (for z-index/layering). */
    fun reorderWidgets(instanceIds: List<String>) {
        update { current ->
            val idToEntry = current.entries.associateBy { it.instanceId }
            val reordered = instanceIds.mapNotNull { idToEntry[it] }
            current.copy(entries = reordered.mapIndexed { index, entry ->
                entry.copy(order = index)
            })
        }
    }

    /** Remove a widget instance entirely. */
    fun removeWidget(instanceId: String) {
        update { current ->
            current.copy(entries = current.entries.filter { it.instanceId != instanceId }
                .mapIndexed { index, entry -> entry.copy(order = index) })
        }
    }

    /** Get all enabled widget entries. */
    fun getEnabledWidgets(): List<WidgetEntry> = _widgets.value.entries.filter { it.config.enabled }

    /** Get a specific widget entry by instance ID. */
    fun getWidget(instanceId: String): WidgetEntry? = _widgets.value.entries.find { it.instanceId == instanceId }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DEBOUNCE_MS)
            persist()
        }
    }

    private fun persist() {
        synchronized(writeLock) {
            if (!dirty.compareAndSet(true, false)) return
            runCatching {
                val text = WidgetStoreCodec.encode(_widgets.value)
                val temp = File(appContext.filesDir, "vanta_widgets.tmp")
                FileOutputStream(temp).use { output ->
                    output.write(text.toByteArray(Charsets.UTF_8))
                    output.flush()
                    output.fd.sync()
                }
                replaceAtomically(temp, widgetFile)
            }.onFailure { error ->
                dirty.set(true)
                android.util.Log.e(TAG, "Widget store save failed", error)
            }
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

    private fun load(): WidgetStoreData {
        if (!widgetFile.exists()) return WidgetStoreData()
        val decoded = runCatching { WidgetStoreCodec.decodeOrNull(widgetFile.readText()) }.getOrNull()
        if (decoded != null) return decoded

        runCatching { widgetFile.copyTo(corruptFile, overwrite = true) }
        widgetFile.delete()
        return WidgetStoreData()
    }

    companion object {
        private const val TAG = "VantaWidgetStore"
        private const val SAVE_DEBOUNCE_MS = 300L
    }
}

/** Stored widget entry with instance ID and config. */
@Serializable
data class WidgetEntry(
    val instanceId: String,
    val widgetId: String,
    val config: WidgetConfig,
    val order: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Root data class for widget store. */
@Serializable
data class WidgetStoreData(
    val schemaVersion: Int = 1,
    val entries: List<WidgetEntry> = emptyList(),
) {
    /** Get entries sorted by order (z-index). */
    val sortedEntries: List<WidgetEntry>
        get() = entries.sortedBy { it.order }
}

/** Codec for serializing/deserializing widget store data. */
object WidgetStoreCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        coerceInputValues = true
        allowStructuredMapKeys = true
    }

    fun encode(data: WidgetStoreData): String = json.encodeToString(data)

    fun decode(string: String): WidgetStoreData = json.decodeFromString(string)

    fun decodeOrNull(string: String): WidgetStoreData? = runCatching { decode(string) }.getOrNull()
}

/**
 * Widget registry for built-in widgets.
 *
 * Provides manifest definitions and factory functions for built-in widgets.
 * External widgets (JS/WASM) would register themselves differently.
 */
object WidgetRegistry {

    /** All built-in widget manifests. */
    val builtInManifests: Map<String, WidgetManifest> = mapOf(
        WidgetIds.ALERT_BOX to alertBoxManifest,
        WidgetIds.EVENT_LIST to eventListManifest,
        WidgetIds.CHAT_OVERLAY to chatOverlayManifest,
        WidgetIds.GOAL_BAR to goalBarManifest,
        WidgetIds.STREAM_LABELS to streamLabelsManifest,
    )

    /** Factory functions for built-in widgets. */
    val factories: Map<String, WidgetFactory> = mapOf(
        WidgetIds.ALERT_BOX to BuiltInWidgets::createAlertBox,
        WidgetIds.EVENT_LIST to BuiltInWidgets::createEventList,
        WidgetIds.CHAT_OVERLAY to BuiltInWidgets::createChatOverlay,
        WidgetIds.GOAL_BAR to BuiltInWidgets::createGoalBar,
        WidgetIds.STREAM_LABELS to BuiltInWidgets::createStreamLabels,
    )

    /** Get manifest for a widget ID. */
    fun getManifest(widgetId: String): WidgetManifest? = builtInManifests[widgetId]

    /** Get factory for a widget ID. */
    fun getFactory(widgetId: String): WidgetFactory? = factories[widgetId]

    /** Check if a widget ID is built-in. */
    fun isBuiltIn(widgetId: String): Boolean = builtInManifests.containsKey(widgetId)

    /** All built-in widget IDs. */
    val builtInIds: List<String> = builtInManifests.keys.toList()
}

/** Factory function type for creating widget instances. */
typealias WidgetFactory = (
    manifest: WidgetManifest,
    config: WidgetConfig,
    context: Context,
    eventBus: WidgetEventBus,
    scope: CoroutineScope,
) -> WidgetInstance

// =========================================================================
// BUILT-IN MANIFESTS
// =========================================================================

private val alertBoxManifest = WidgetManifest(
    id = WidgetIds.ALERT_BOX,
    name = "Alert Box",
    version = "1.0.0",
    author = "VANTA Live",
    description = "Animated alerts for follows, subs, donations, hosts, and raids",
    permissions = WidgetPermissions(
        network = false,
        storage = false,
        streamEvents = true,
        streamMetadata = false,
        streamControl = false,
    ),
    entryPoint = "com.vanta.live.widgets.BuiltInWidgets.createAlertBox",
    configSchema = AlertBoxConfigSchema.JSON,
)

private val eventListManifest = WidgetManifest(
    id = WidgetIds.EVENT_LIST,
    name = "Event List",
    version = "1.0.0",
    author = "VANTA Live",
    description = "Scrolling list of recent stream events",
    permissions = WidgetPermissions(
        network = false,
        storage = false,
        streamEvents = true,
        streamMetadata = false,
        streamControl = false,
    ),
    entryPoint = "com.vanta.live.widgets.BuiltInWidgets.createEventList",
    configSchema = EventListConfigSchema.JSON,
)

private val chatOverlayManifest = WidgetManifest(
    id = WidgetIds.CHAT_OVERLAY,
    name = "Chat Overlay",
    version = "1.0.0",
    author = "VANTA Live",
    description = "Floating chat messages with avatars and badges",
    permissions = WidgetPermissions(
        network = false,
        storage = false,
        streamEvents = true,
        streamMetadata = false,
        streamControl = false,
    ),
    entryPoint = "com.vanta.live.widgets.BuiltInWidgets.createChatOverlay",
    configSchema = ChatOverlayConfigSchema.JSON,
)

private val goalBarManifest = WidgetManifest(
    id = WidgetIds.GOAL_BAR,
    name = "Goal Bar",
    version = "1.0.0",
    author = "VANTA Live",
    description = "Progress bar for donation/sub goals with milestones",
    permissions = WidgetPermissions(
        network = false,
        storage = false,
        streamEvents = true,
        streamMetadata = false,
        streamControl = false,
    ),
    entryPoint = "com.vanta.live.widgets.BuiltInWidgets.createGoalBar",
    configSchema = GoalBarConfigSchema.JSON,
)

private val streamLabelsManifest = WidgetManifest(
    id = WidgetIds.STREAM_LABELS,
    name = "Stream Labels",
    version = "1.0.0",
    author = "VANTA Live",
    description = "Text labels for latest events and session stats (OBS overlay)",
    permissions = WidgetPermissions(
        network = false,
        storage = false,
        streamEvents = true,
        streamMetadata = false,
        streamControl = false,
    ),
    entryPoint = "com.vanta.live.widgets.BuiltInWidgets.createStreamLabels",
    configSchema = StreamLabelsConfigSchema.JSON,
)

/** JSON Schema definitions for widget configs (simplified). */
object AlertBoxConfigSchema {
    const val JSON = """
        {
            "type": "object",
            "properties": {
                "showFollowers": {"type": "boolean"},
                "showSubscriptions": {"type": "boolean"},
                "showReSubscriptions": {"type": "boolean"},
                "showGiftSubs": {"type": "boolean"},
                "showDonations": {"type": "boolean"},
                "showHosts": {"type": "boolean"},
                "showRaids": {"type": "boolean"},
                "minDonationAmount": {"type": "number", "minimum": 0},
                "displayDurationMs": {"type": "integer", "minimum": 1000},
                "maxConcurrent": {"type": "integer", "minimum": 1, "maximum": 10},
                "animation": {"type": "string", "enum": ["NONE", "FADE", "SLIDE", "SCALE", "BOUNCE", "SHAKE"]},
                "soundEnabled": {"type": "boolean"},
                "soundVolume": {"type": "number", "minimum": 0, "maximum": 1},
                "customSoundUrl": {"type": "string"},
                "layoutDirection": {"type": "string", "enum": ["TOP_TO_BOTTOM", "BOTTOM_TO_TOP", "LEFT_TO_RIGHT", "RIGHT_TO_LEFT"]},
                "usernameFilter": {"type": "string"},
                "followerTemplate": {"type": "string"},
                "subTemplate": {"type": "string"},
                "reSubTemplate": {"type": "string"},
                "giftSubTemplate": {"type": "string"},
                "donationTemplate": {"type": "string"},
                "hostTemplate": {"type": "string"},
                "raidTemplate": {"type": "string"},
                "backgroundColor": {"type": "string", "format": "color"},
                "textColor": {"type": "string", "format": "color"},
                "accentColor": {"type": "string", "format": "color"},
                "fontFamily": {"type": "string"},
                "fontSize": {"type": "number", "minimum": 8, "maximum": 72},
                "borderRadius": {"type": "number", "minimum": 0, "maximum": 50},
                "padding": {"type": "number", "minimum": 0, "maximum": 50},
                "spacing": {"type": "number", "minimum": 0, "maximum": 50},
                "showAvatar": {"type": "boolean"},
                "avatarSize": {"type": "number", "minimum": 16, "maximum": 128},
                "showIcon": {"type": "boolean"},
                "customIcons": {"type": "object"}
            }
        }
    """.trimIndent()
}

object EventListConfigSchema {
    const val JSON = """
        {
            "type": "object",
            "properties": {
                "showFollowers": {"type": "boolean"},
                "showSubscriptions": {"type": "boolean"},
                "showDonations": {"type": "boolean"},
                "showHosts": {"type": "boolean"},
                "showRaids": {"type": "boolean"},
                "showChatMessages": {"type": "boolean"},
                "maxEvents": {"type": "integer", "minimum": 10, "maximum": 500},
                "autoScroll": {"type": "boolean"},
                "groupEvents": {"type": "boolean"},
                "groupWindowMs": {"type": "integer", "minimum": 1000},
                "backgroundColor": {"type": "string", "format": "color"},
                "textColor": {"type": "string", "format": "color"},
                "accentColor": {"type": "string", "format": "color"},
                "fontFamily": {"type": "string"},
                "fontSize": {"type": "number", "minimum": 8, "maximum": 32},
                "itemSpacing": {"type": "number", "minimum": 0, "maximum": 20},
                "padding": {"type": "number", "minimum": 0, "maximum": 50},
                "showAvatars": {"type": "boolean"},
                "avatarSize": {"type": "number", "minimum": 16, "maximum": 64},
                "showTimestamps": {"type": "boolean"},
                "timestampFormat": {"type": "string"},
                "usernameFilter": {"type": "string"},
                "minDonationAmount": {"type": "number", "minimum": 0}
            }
        }
    """.trimIndent()
}

object ChatOverlayConfigSchema {
    const val JSON = """
        {
            "type": "object",
            "properties": {
                "maxMessages": {"type": "integer", "minimum": 10, "maximum": 500},
                "messageLifetimeMs": {"type": "integer", "minimum": 0},
                "showTimestamps": {"type": "boolean"},
                "timestampFormat": {"type": "string"},
                "hideCommands": {"type": "boolean"},
                "blockWords": {"type": "array", "items": {"type": "string"}},
                "requireFollower": {"type": "boolean"},
                "requireSubscriber": {"type": "boolean"},
                "backgroundColor": {"type": "string", "format": "color"},
                "textColor": {"type": "string", "format": "color"},
                "usernameColor": {"type": "string", "format": "color"},
                "modColor": {"type": "string", "format": "color"},
                "subscriberColor": {"type": "string", "format": "color"},
                "vipColor": {"type": "string", "format": "color"},
                "fontFamily": {"type": "string"},
                "fontSize": {"type": "number", "minimum": 8, "maximum": 32},
                "lineSpacing": {"type": "number", "minimum": 0, "maximum": 20},
                "padding": {"type": "number", "minimum": 0, "maximum": 50},
                "messageSpacing": {"type": "number", "minimum": 0, "maximum": 20},
                "borderRadius": {"type": "number", "minimum": 0, "maximum": 50},
                "animationDurationMs": {"type": "integer", "minimum": 0, "maximum": 2000},
                "fadeOutDurationMs": {"type": "integer", "minimum": 0, "maximum": 2000},
                "alignment": {"type": "string", "enum": ["TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT", "BOTTOM_RIGHT", "CENTER"]},
                "maxWidthPercent": {"type": "number", "minimum": 0.1, "maximum": 1.0},
                "showAvatars": {"type": "boolean"},
                "avatarSize": {"type": "number", "minimum": 16, "maximum": 64},
                "showBadges": {"type": "boolean"}
            }
        }
    """.trimIndent()
}

object GoalBarConfigSchema {
    const val JSON = """
        {
            "type": "object",
            "properties": {
                "title": {"type": "string"},
                "goalAmount": {"type": "number", "minimum": 1},
                "currentAmount": {"type": "number", "minimum": 0},
                "currency": {"type": "string"},
                "showPercentage": {"type": "boolean"},
                "showAmount": {"type": "boolean"},
                "barStyle": {"type": "string", "enum": ["FILL", "SEGMENTED", "CIRCULAR"]},
                "backgroundColor": {"type": "string", "format": "color"},
                "fillColor": {"type": "string", "format": "color"},
                "textColor": {"type": "string", "format": "color"},
                "titleColor": {"type": "string", "format": "color"},
                "fontFamily": {"type": "string"},
                "fontSize": {"type": "number", "minimum": 8, "maximum": 32},
                "titleFontSize": {"type": "number", "minimum": 8, "maximum": 48},
                "borderRadius": {"type": "number", "minimum": 0, "maximum": 50},
                "height": {"type": "number", "minimum": 10, "maximum": 200},
                "padding": {"type": "number", "minimum": 0, "maximum": 50},
                "showBorder": {"type": "boolean"},
                "borderColor": {"type": "string", "format": "color"},
                "borderWidth": {"type": "number", "minimum": 0, "maximum": 10},
                "animateChanges": {"type": "boolean"},
                "animationDurationMs": {"type": "integer", "minimum": 0, "maximum": 2000},
                "milestones": {
                    "type": "array",
                    "items": {
                        "type": "object",
                        "properties": {
                            "amount": {"type": "number"},
                            "label": {"type": "string"},
                            "color": {"type": "string", "format": "color"}
                        }
                    }
                }
            }
        }
    """.trimIndent()
}

object StreamLabelsConfigSchema {
    const val JSON = """
        {
            "type": "object",
            "properties": {
                "showLatestFollower": {"type": "boolean"},
                "showLatestSubscriber": {"type": "boolean"},
                "showLatestDonation": {"type": "boolean"},
                "showLatestCheer": {"type": "boolean"},
                "showLatestHost": {"type": "boolean"},
                "showLatestRaid": {"type": "boolean"},
                "showSessionStats": {"type": "boolean"},
                "followerTemplate": {"type": "string"},
                "subscriberTemplate": {"type": "string"},
                "donationTemplate": {"type": "string"},
                "cheerTemplate": {"type": "string"},
                "hostTemplate": {"type": "string"},
                "raidTemplate": {"type": "string"},
                "totalFollowersTemplate": {"type": "string"},
                "totalSubscribersTemplate": {"type": "string"},
                "totalDonationsTemplate": {"type": "string"},
                "totalBitsTemplate": {"type": "string"},
                "backgroundColor": {"type": "string", "format": "color"},
                "textColor": {"type": "string", "format": "color"},
                "labelColor": {"type": "string", "format": "color"},
                "valueColor": {"type": "string", "format": "color"},
                "fontFamily": {"type": "string"},
                "fontSize": {"type": "number", "minimum": 8, "maximum": 48},
                "labelFontSize": {"type": "number", "minimum": 8, "maximum": 32},
                "lineSpacing": {"type": "number", "minimum": 0, "maximum": 50},
                "padding": {"type": "number", "minimum": 0, "maximum": 50},
                "alignment": {"type": "string", "enum": ["LEFT", "CENTER", "RIGHT"]},
                "scrollEnabled": {"type": "boolean"},
                "scrollSpeed": {"type": "number", "minimum": 10, "maximum": 200}
            }
        }
    """.trimIndent()
}