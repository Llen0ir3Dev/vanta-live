package com.vanta.live.webrtc

import kotlinx.serialization.Serializable
import org.webrtc.SessionDescription

@Serializable
sealed class SignalingMessage {
    @Serializable
    data class Offer(
        val sdp: String,
        val sessionId: String,
        val senderId: String,
    ) : SignalingMessage()

    @Serializable
    data class Answer(
        val sdp: String,
        val sessionId: String,
        val senderId: String,
    ) : SignalingMessage()

    @Serializable
    data class IceCandidate(
        val candidate: String,
        val sdpMid: String,
        val sdpMLineIndex: Int,
        val sessionId: String,
        val senderId: String,
    ) : SignalingMessage()

    @Serializable
    data class PairingRequest(
        val sessionId: String,
        val deviceName: String,
        val deviceType: DeviceType,
        val capabilities: Capabilities,
    ) : SignalingMessage()

    @Serializable
    data class PairingResponse(
        val accepted: Boolean,
        val sessionId: String,
        val hostId: String,
        val error: String?,
    ) : SignalingMessage()

    @Serializable
    data class ControlMessage(
        val sessionId: String,
        val action: ControlAction,
        val payload: String?,
    ) : SignalingMessage()

    @Serializable
    data class Error(
        val code: Int,
        val message: String,
        val sessionId: String?,
    ) : SignalingMessage()

    @Serializable
    data class Heartbeat(
        val sessionId: String,
        val timestamp: Long,
    ) : SignalingMessage()

    @Serializable
    enum class DeviceType { Phone, Tablet, Desktop, Unknown }

    @Serializable
    data class Capabilities(
        val videoCodecs: List<String> = listOf("H264", "VP8", "VP9"),
        val audioCodecs: List<String> = listOf("OPUS", "ISAC"),
        val maxResolution: Resolution = Resolution(1920, 1080),
        val maxFps: Int = 60,
        val supportsHdr: Boolean = false,
    )

    @Serializable
    data class Resolution(val width: Int, val height: Int)

    @Serializable
    enum class ControlAction {
        SwitchCamera, ToggleTorch, SetZoom, SetFocus, MuteAudio, UnmuteAudio, Disconnect
    }
}

fun SessionDescription.toSignalingOffer(sessionId: String, senderId: String): SignalingMessage.Offer =
    SignalingMessage.Offer(sdp = description, sessionId = sessionId, senderId = senderId)

fun SessionDescription.toSignalingAnswer(sessionId: String, senderId: String): SignalingMessage.Answer =
    SignalingMessage.Answer(sdp = description, sessionId = sessionId, senderId = senderId)

fun org.webrtc.IceCandidate.toSignalingCandidate(sessionId: String, senderId: String): SignalingMessage.IceCandidate =
    SignalingMessage.IceCandidate(
        candidate = sdp,
        sdpMid = sdpMid!!,
        sdpMLineIndex = sdpMLineIndex,
        sessionId = sessionId,
        senderId = senderId,
    )