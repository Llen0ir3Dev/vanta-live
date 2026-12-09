package com.vanta.live.streaming

import kotlinx.serialization.Serializable

/**
 * Real-time streaming health metrics.
 *
 * Published periodically by [StreamingSession] to observers.
 * All values are snapshot values at the time of emission.
 */
@Serializable
data class StreamHealth(
    /** Current video bitrate in kbps (measured over last window). */
    val videoBitrateKbps: Int = 0,
    /** Current audio bitrate in kbps (measured over last window). */
    val audioBitrateKbps: Int = 0,
    /** Current effective frame rate (frames actually sent per second). */
    val fps: Int = 0,
    /** Frames dropped by encoder or network since session start. */
    val droppedFrames: Long = 0L,
    /** Total frames sent since session start. */
    val totalFramesSent: Long = 0L,
    /** Round-trip time to server in milliseconds (RTMP ping-pong or SRT RTT). */
    val rttMs: Int = 0,
    /** Send buffer health: 0.0 = empty (starving), 1.0 = full (healthy). */
    val bufferHealth: Float = 1f,
    /** Current connection state. */
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    /** Human-readable status message. */
    val statusMessage: String = "",
    /** Timestamp when this snapshot was taken (System.currentTimeMillis()). */
    val timestampMs: Long = System.currentTimeMillis(),
) {
    /** Returns true if the stream is currently healthy enough for live viewing. */
    val isHealthy: Boolean
        get() = connectionState == ConnectionState.CONNECTED &&
                bufferHealth > 0.2f &&
                fps > 0 &&
                droppedFrames.toDouble() / (totalFramesSent + droppedFrames).coerceAtLeast(1) < 0.1

    /** Returns a summary string for logging/debugging. */
    override fun toString(): String {
        return "StreamHealth(videoBitrate=${videoBitrateKbps}kbps, audioBitrate=${audioBitrateKbps}kbps, " +
               "fps=$fps, dropped=$droppedFrames, rtt=${rttMs}ms, buffer=${(bufferHealth * 100).toInt()}%, " +
               "state=$connectionState)"
    }
}

/** Connection lifecycle states. */
@Serializable
enum class ConnectionState {
    /** Not connected, not trying. */
    DISCONNECTED,
    /** Resolving DNS, establishing TCP/TLS. */
    CONNECTING,
    /** RTMP handshake / SRT handshake in progress. */
    HANDSHAKING,
    /** Authenticated, publishing stream. */
    CONNECTED,
    /** Reconnecting after a transient failure. */
    RECONNECTING,
    /** Terminal error state. */
    ERROR,
}