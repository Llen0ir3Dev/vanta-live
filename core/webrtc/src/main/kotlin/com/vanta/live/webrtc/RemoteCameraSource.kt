package com.vanta.live.webrtc

import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceType
import kotlinx.serialization.Serializable

@Serializable
data class RemoteCameraConfig(
    val peerId: String,
    val sessionId: String,
    val videoTrackId: String,
    val audioTrackId: String?,
    val preferredResolution: Resolution = Resolution(1280, 720),
    val maxBitrateKbps: Int = 4000,
    val maxFps: Int = 30,
) : SourceConfig(
    id = "remote_$peerId",
    type = SourceType.REMOTE_CAMERA,
    name = "Remote Camera ($peerId)",
    transform = SourceConfig.Transform.identity(),
    visible = true,
    locked = false,
) {
    @Serializable
    data class Resolution(val width: Int, val height: Int)
}

@Serializable
data class RemoteCameraState(
    val peerId: String,
    val connectionState: PeerConnectionState = PeerConnectionState.New,
    val videoStats: VideoStats? = null,
    val audioStats: AudioStats? = null,
    val lastFrameMs: Long = 0,
)

@Serializable
data class VideoStats(
    val framesReceived: Long,
    val framesDecoded: Long,
    val framesDropped: Long,
    val frameWidth: Int,
    val frameHeight: Int,
    val fps: Int,
    val bitrateKbps: Int,
    val decodeTimeMs: Double,
    val jitterMs: Double,
)

@Serializable
data class AudioStats(
    val packetsReceived: Long,
    val packetsLost: Long,
    val bitrateKbps: Int,
    val audioLevel: Double,
    val jitterMs: Double,
)

@Serializable
enum class PeerConnectionState {
    New, Connecting, Connected, Disconnected, Failed, Closed
}