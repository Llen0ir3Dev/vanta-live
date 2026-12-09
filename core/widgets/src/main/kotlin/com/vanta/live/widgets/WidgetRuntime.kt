package com.vanta.live.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope

/**
 * Interface for loading and running widgets.
 *
 * Implementations handle the widget lifecycle: loading the entry point,
 * providing the sandboxed environment, rendering the Composable, and cleanup.
 *
 * For built-in widgets, this delegates to [BuiltInWidgets].
 * For future JS/WASM widgets, this would integrate with QuickJS/WASM runtime.
 */
interface WidgetRuntime {

    /**
     * Load a widget from its manifest and configuration.
     *
     * Validates the manifest, checks permissions, prepares the sandbox,
     * and returns a [WidgetInstance] ready to render.
     *
     * @param manifest Widget manifest describing the widget.
     * @param config User-provided configuration (validated against manifest.configSchema).
     * @param context Android context for resources, file access, etc.
     * @param eventBus Event bus for stream events.
     * @param scope Coroutine scope tied to the widget's lifecycle.
     * @return WidgetInstance that can be rendered and disposed.
     * @throws WidgetLoadException if manifest is invalid, permissions denied, or entry point not found.
     */
    fun load(
        manifest: WidgetManifest,
        config: WidgetConfig,
        context: Context,
        eventBus: WidgetEventBus,
        scope: CoroutineScope,
    ): WidgetInstance

    /**
     * Render a loaded widget instance.
     *
     * Returns a @Composable that hosts the widget. The runtime handles
     * positioning, clipping, and transform via [WidgetLayer].
     *
     * @param instance The loaded widget instance.
     * @param config Current widget configuration (may have been updated).
     * @return Composable that renders the widget.
     */
    @Composable
    fun render(instance: WidgetInstance, config: WidgetConfig): Unit

    /**
     * Dispose of a widget instance and release all resources.
     *
     * Cancels coroutines, closes channels, releases native resources.
     * Called when widget is removed or app shuts down.
     */
    fun dispose(instance: WidgetInstance): Unit

    /**
     * Validate a widget config against its manifest's configSchema.
     *
     * @return null if valid, error message if invalid.
     */
    fun validateConfig(manifest: WidgetManifest, config: WidgetConfig): String?
}

/**
 * A loaded, ready-to-render widget instance.
 *
 * Holds the widget's entry point, sandbox capabilities, and lifecycle state.
 */
interface WidgetInstance {

    /** The widget's manifest. */
    val manifest: WidgetManifest

    /** Current configuration. */
    var config: WidgetConfig

    /** Unique instance ID (multiple instances of same widget can exist). */
    val instanceId: String

    /** Whether the widget is currently mounted/rendering. */
    val isMounted: Boolean

    /** Capabilities granted based on manifest permissions. */
    val capabilities: WidgetCapabilities

    /** Update the widget's configuration at runtime. */
    fun updateConfig(newConfig: WidgetConfig)

    /** Called when the widget enters composition. */
    fun onMount()

    /** Called when the widget leaves composition. */
    fun onUnmount()
}

/**
 * Capabilities provided to widgets based on declared permissions.
 *
 * The runtime creates these wrappers that enforce permission checks.
 * Widgets receive these via [WidgetInstance.capabilities] and must use
 * them instead of direct Android APIs.
 */
interface WidgetCapabilities {

    /** Network access (requires manifest.permissions.network). */
    val network: WidgetNetwork

    /** Private storage access (requires manifest.permissions.storage). */
    val storage: WidgetStorage

    /** Stream events access (requires manifest.permissions.streamEvents). */
    val events: WidgetEventAccess

    /** Stream metadata access (requires manifest.permissions.streamMetadata). */
    val metadata: WidgetMetadataAccess

    /** Stream control (requires manifest.permissions.streamControl). */
    val control: WidgetControlAccess
}

/** Network capability - wrapper around HTTP client. */
interface WidgetNetwork {
    /** Make an HTTP request. Throws if permission not granted. */
    suspend fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
        timeoutMs: Int = 10000,
    ): WidgetNetworkResponse

    /** Open a WebSocket connection. Throws if permission not granted. */
    fun webSocket(
        url: String,
        onMessage: (String) -> Unit,
        onClose: (Int, String) -> Unit,
        onError: (Throwable) -> Unit,
    ): WidgetWebSocket
}

/** Network response. */
data class WidgetNetworkResponse(
    val statusCode: Int,
    val headers: Map<String, List<String>>,
    val body: String,
    val success: Boolean = statusCode in 200..299,
)

/** WebSocket handle. */
interface WidgetWebSocket {
    fun send(text: String)
    fun send(bytes: ByteArray)
    fun close(code: Int = 1000, reason: String = "")
    val isOpen: Boolean
}

/** Private storage capability - sandboxed file access. */
interface WidgetStorage {
    /** Get the widget's private directory. Throws if permission not granted. */
    val directory: java.io.File

    /** Read a file as string. */
    suspend fun readText(name: String): String?

    /** Write a file. */
    suspend fun writeText(name: String, content: String)

    /** Delete a file. */
    suspend fun delete(name: String): Boolean

    /** List files. */
    suspend fun list(): List<String>

    /** Check if file exists. */
    suspend fun exists(name: String): Boolean

    /** Read bytes. */
    suspend fun readBytes(name: String): ByteArray?

    /** Write bytes. */
    suspend fun writeBytes(name: String, content: ByteArray)
}

/** Stream events access. */
interface WidgetEventAccess {
    /** Subscribe to events (returns a channel). */
    fun subscribe(): kotlinx.coroutines.channels.ReceiveChannel<WidgetEvent>

    /** Get recent event history. */
    val recentEvents: List<WidgetEvent>
}

/** Stream metadata access. */
interface WidgetMetadataAccess {
    /** Current stream metadata. */
    val current: StreamMetadata?

    /** Observe metadata changes. */
    val observe: kotlinx.coroutines.flow.StateFlow<StreamMetadata?>
}

/** Stream control access. */
interface WidgetControlAccess {
    /** Request to go live (shows system dialog). */
    suspend fun requestGoLive(title: String, category: String?): Boolean

    /** Request to end stream. */
    suspend fun requestEndStream(): Boolean

    /** Update stream metadata. */
    suspend fun updateMetadata(title: String, category: String?): Boolean
}

/**
 * Default implementation of [WidgetCapabilities] that enforces permissions.
 */
class DefaultWidgetCapabilities(
    private val permissions: WidgetPermissions,
    private val eventBus: WidgetEventBus,
    private val widgetId: String,
    private val context: Context,
) : WidgetCapabilities {

    override val network: WidgetNetwork = object : WidgetNetwork {
        override suspend fun request(
            url: String,
            method: String,
            headers: Map<String, String>,
            body: String?,
            timeoutMs: Int,
        ): WidgetNetworkResponse {
            if (!permissions.network) throw SecurityException("Network permission not granted for widget $widgetId")
            // TODO: Implement actual HTTP client (OkHttp/Ktor)
            return WidgetNetworkResponse(501, emptyMap(), "Not implemented", false)
        }

        override fun webSocket(
            url: String,
            onMessage: (String) -> Unit,
            onClose: (Int, String) -> Unit,
            onError: (Throwable) -> Unit,
        ): WidgetWebSocket {
            if (!permissions.network) throw SecurityException("Network permission not granted for widget $widgetId")
            // TODO: Implement WebSocket
            return object : WidgetWebSocket {
                override fun send(text: String) {}
                override fun send(bytes: ByteArray) {}
                override fun close(code: Int, reason: String) {}
                override val isOpen = false
            }
        }
    }

    override val storage: WidgetStorage = object : WidgetStorage {
        private val dir = context.getDir("widget_$widgetId", Context.MODE_PRIVATE)

        override val directory: java.io.File
            get() {
                if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
                return dir
            }

        override suspend fun readText(name: String): String? {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            val file = File(dir, name)
            return if (file.exists()) file.readText() else null
        }

        override suspend fun writeText(name: String, content: String) {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            val file = File(dir, name)
            file.writeText(content)
        }

        override suspend fun delete(name: String): Boolean {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            return File(dir, name).delete()
        }

        override suspend fun list(): List<String> {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            return dir.list()?.toList() ?: emptyList()
        }

        override suspend fun exists(name: String): Boolean {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            return File(dir, name).exists()
        }

        override suspend fun readBytes(name: String): ByteArray? {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            val file = File(dir, name)
            return if (file.exists()) file.readBytes() else null
        }

        override suspend fun writeBytes(name: String, content: ByteArray) {
            if (!permissions.storage) throw SecurityException("Storage permission not granted for widget $widgetId")
            File(dir, name).writeBytes(content)
        }
    }

    override val events: WidgetEventAccess = object : WidgetEventAccess {
        override fun subscribe(): kotlinx.coroutines.channels.ReceiveChannel<WidgetEvent> {
            if (!permissions.streamEvents) throw SecurityException("StreamEvents permission not granted for widget $widgetId")
            return eventBus.subscribe(widgetId)
        }

        override val recentEvents: List<WidgetEvent> = emptyList() // TODO: implement history
    }

    override val metadata: WidgetMetadataAccess = object : WidgetMetadataAccess {
        override val current: StreamMetadata?
            get() {
                if (!permissions.streamMetadata) throw SecurityException("StreamMetadata permission not granted for widget $widgetId")
                return eventBus.streamMetadata.value
            }

        override val observe: kotlinx.coroutines.flow.StateFlow<StreamMetadata?>
            get() {
                if (!permissions.streamMetadata) throw SecurityException("StreamMetadata permission not granted for widget $widgetId")
                return eventBus.streamMetadata
            }
    }

    override val control: WidgetControlAccess = object : WidgetControlAccess {
        override suspend fun requestGoLive(title: String, category: String?): Boolean {
            if (!permissions.streamControl) throw SecurityException("StreamControl permission not granted for widget $widgetId")
            // TODO: Integrate with streaming module
            return false
        }

        override suspend fun requestEndStream(): Boolean {
            if (!permissions.streamControl) throw SecurityException("StreamControl permission not granted for widget $widgetId")
            // TODO: Integrate with streaming module
            return false
        }

        override suspend fun updateMetadata(title: String, category: String?): Boolean {
            if (!permissions.streamMetadata) throw SecurityException("StreamMetadata permission not granted for widget $widgetId")
            // TODO: Integrate with streaming module
            return false
        }
    }
}

/** Exception thrown when widget loading fails. */
class WidgetLoadException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Exception thrown when widget config validation fails. */
class WidgetConfigException(message: String) : Exception(message)