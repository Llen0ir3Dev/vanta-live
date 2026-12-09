package com.vanta.live.remote

import com.vanta.live.webrtc.PeerConnectionState
import kotlinx.serialization.Serializable
import org.webrtc.MediaStreamTrack
import org.webrtc.VideoTrack

/**
 * Information about a connected guest camera.
 *
 * This represents a single remote peer that has joined the session
 * and is providing a camera feed.
 */
@Serializable
data class GuestInfo(
    /** Unique peer identifier assigned by signaling server */
    val peerId: String,

    /** Display name (can be edited by host) */
    val name: String,

    /** Incoming video track from this peer */
    val cameraTrack: VideoTrack? = null,

    /** Incoming audio track from this peer (optional) */
    val audioTrack: MediaStreamTrack? = null,

    /** Current WebRTC connection state */
    val connectionState: ConnectionState = ConnectionState.CONNECTING,

    /** When this guest joined (epoch ms) */
    val joinedAt: Long = System.currentTimeMillis(),

    /** Capabilities advertised by the guest */
    val capabilities: GuestCapabilities = GuestCapabilities(),

    /** Whether the host has muted this guest's audio */
    val isAudioMuted: Boolean = false,

    /** Whether the host has hidden this guest's video */
    val isVideoHidden: Boolean = false,
) {
    /** Human-readable connection status for UI */
    val statusText: String
        get() = when (connectionState) {
            ConnectionState.CONNECTING -> "Connecting…"
            ConnectionState.CONNECTED -> "Live"
            ConnectionState.DISCONNECTED -> "Disconnected"
            ConnectionState.FAILED -> "Failed"
            ConnectionState.CLOSED -> "Left"
        }

    /** Whether the guest is currently streaming video */
    val isStreaming: Boolean
        get() = connectionState == ConnectionState.CONNECTED && cameraTrack != null
}

/**
 * High-level connection states for UI display.
 */
sealed interface ConnectionState {
    object CONNECTING : ConnectionState
    object CONNECTED : ConnectionState
    data class DISCONNECTED(val reason: String) : ConnectionState
    data class FAILED(val error: String) : ConnectionState
    object CLOSED : ConnectionState
}

/**
 * Capabilities advertised by a remote camera peer.
 */
@Serializable
data class GuestCapabilities(
    /** Supports video streaming */
    val supportsVideo: Boolean = true,

    /** Supports audio streaming */
    val supportsAudio: Boolean = false,

    /** Supports camera control via data channel */
    val supportsDataChannel: Boolean = true,

    /** Maximum video width */
    val maxVideoWidth: Int = 1920,

    /** Maximum video height */
    val maxVideoHeight: Int = 1080,

    /** Maximum bitrate in kbps */
    val maxBitrateKbps: Int = 8000,

    /** Preferred video codecs */
    val preferredCodecs: List<String> = listOf("VP9", "VP8", "H264"),

    /** Camera IDs available on the guest device */
    val availableCameras: List<String> = listOf("back", "front"),

    /** Supports torch/flash */
    val supportsTorch: Boolean = false,

    /** Supports zoom */
    val supportsZoom: Boolean = true,

    /** Maximum zoom ratio */
    val maxZoomRatio: Float = 10.0f,
)