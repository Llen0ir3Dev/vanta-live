package com.vanta.live.streaming

import kotlinx.serialization.Serializable

/**
 * Streaming phase representing the current lifecycle state of a streaming session.
 */
enum class StreamPhase {
    /** Not streaming, not connecting. */
    IDLE,
    /** Resolving DNS, establishing TCP/TLS, RTMP/SRT handshake. */
    CONNECTING,
    /** Actively publishing stream. */
    STREAMING,
    /** Reconnecting after a transient failure (network hiccup, server 5xx). */
    RECONNECTING,
    /** Terminal error state — user action required. */
    ERROR,
}

/**
 * Complete streaming state published by [StreamStatusBus].
 *
 * The foreground service owns the lifecycle and writes here; the UI only observes.
 */
@Serializable
data class StreamState(
    /** Current streaming phase. */
    val phase: StreamPhase = StreamPhase.IDLE,
    /** Real-time health metrics (null when not streaming). */
    val health: StreamHealth? = null,
    /** Terminal error message (only when phase == ERROR). */
    val error: String? = null,
    /** Session start timestamp (elapsedRealtime) — 0 when not streaming. */
    val sessionStartMs: Long = 0L,
    /** Transient notice shown once as a snackbar. */
    val notice: String? = null,
) {
    /** True when a session is being established. */
    val isBusy: Boolean
        get() = phase == StreamPhase.CONNECTING || phase == StreamPhase.RECONNECTING

    /** True when actively streaming or reconnecting. */
    val isActive: Boolean
        get() = phase == StreamPhase.STREAMING || phase == StreamPhase.RECONNECTING

    /** True when there is any ongoing streaming activity. */
    val isRunningOrBusy: Boolean
        get() = isBusy || isActive

    /** Formatted elapsed time for display. */
    val elapsedMs: Long
        get() = if (sessionStartMs > 0 && isActive) {
            (android.os.SystemClock.elapsedRealtime() - sessionStartMs).coerceAtLeast(0L)
        } else 0L
}