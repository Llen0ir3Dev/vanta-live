package com.vanta.live.widgets

import kotlinx.serialization.Serializable

/**
 * Manifest describing a widget's identity, capabilities, and entry point.
 *
 * This is the contract between the widget author and the runtime. The runtime
 * validates the manifest before loading and enforces declared permissions.
 *
 * For built-in widgets, this is generated programmatically. For external widgets
 * (future JS/WASM), this would be loaded from a manifest.json file bundled with
 * the widget package.
 */
@Serializable
data class WidgetManifest(
    /** Unique widget identifier (reverse-DNS recommended, e.g. "com.vanta.live.alertbox"). */
    val id: String,

    /** Human-readable display name. */
    val name: String,

    /** Semantic version of the widget. */
    val version: String,

    /** Author/organization name. */
    val author: String = "VANTA Live",

    /** Short description shown in the widget picker. */
    val description: String = "",

    /** Permissions the widget requests. Runtime enforces these. */
    val permissions: WidgetPermissions = WidgetPermissions(),

    /**
     * Fully-qualified class name of the @Composable entry point.
     *
     * For built-in widgets, this is a native Kotlin Composable class.
     * For future JS/WASM widgets, this would be a module export name.
     */
    val entryPoint: String,

    /**
     * JSON Schema (Draft 2020-12) describing the widget's configuration shape.
     *
     * Used by the editor to generate a config UI and by the runtime to validate
     * user-provided config before passing it to the widget.
     */
    val configSchema: String = "{}",
)

/**
 * Permissions a widget can request. The runtime enforces these by providing
 * capability wrappers (e.g., [WidgetNetwork], [WidgetStorage]) that throw
 * if the permission wasn't declared.
 */
@Serializable
data class WidgetPermissions(
    /** Allow outbound network requests (HTTP/WebSocket). */
    val network: Boolean = false,

    /** Allow reading/writing to the widget's private storage directory. */
    val storage: Boolean = false,

    /** Allow access to stream events (followers, subs, donations, chat). */
    val streamEvents: Boolean = true,

    /** Allow reading stream metadata (title, category, status). */
    val streamMetadata: Boolean = false,

    /** Allow controlling stream state (go live, end stream). */
    val streamControl: Boolean = false,
)

/** Built-in widget IDs for type-safe references. */
object WidgetIds {
    const val ALERT_BOX = "com.vanta.live.alertbox"
    const val EVENT_LIST = "com.vanta.live.eventlist"
    const val CHAT_OVERLAY = "com.vanta.live.chatoverlay"
    const val GOAL_BAR = "com.vanta.live.goalbar"
    const val STREAM_LABELS = "com.vanta.live.streamlabels"
}