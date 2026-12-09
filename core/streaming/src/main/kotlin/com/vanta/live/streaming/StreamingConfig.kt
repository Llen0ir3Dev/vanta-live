package com.vanta.live.streaming

import com.vanta.live.audiofx.AudioProcessor
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Configuration for a streaming session (RTMP or SRT).
 *
 * All values are validated in [sanitized] before use.
 */
@Serializable
data class StreamingConfig(
    /** The full server URL, e.g. "rtmp://live.example.com/app" or "srt://live.example.com:9000". */
    val serverUrl: String = "",
    /** Stream key provided by the streaming platform (appended to URL for RTMP). */
    val streamKey: String = "",
    /** Video bitrate in kbps. */
    val videoBitrateKbps: Int = 4000,
    /** Target frame rate. */
    val fps: Int = 30,
    /** Output resolution width. */
    val width: Int = 1280,
    /** Output resolution height. */
    val height: Int = 720,
    /** Keyframe interval in seconds. */
    val keyframeIntervalSeconds: Int = 2,
    /** Video codec profile to use. */
    val videoCodec: VideoCodec = VideoCodec.H264_BASELINE,
    /** Audio bitrate in kbps. */
    val audioBitrateKbps: Int = 128,
    /** Audio sample rate in Hz. */
    val audioSampleRate: Int = 48_000,
    /** Audio channel count (1 = mono, 2 = stereo). */
    val audioChannelCount: Int = 1,
    /** Whether to enable hardware acceleration for encoding. */
    val hardwareAcceleration: Boolean = true,
    /** Connection timeout in milliseconds. */
    val connectionTimeoutMs: Int = 10_000,
    /** Socket read/write timeout in milliseconds. */
    val socketTimeoutMs: Int = 5_000,
    /** Enable TLS/SSL for RTMPS/SRTS. */
    val useTls: Boolean = false,
    /** Allow self-signed certificates (for testing only). */
    val allowSelfSigned: Boolean = false,
    /** Optional real-time audio processor for effects (noise gate, compressor, EQ, etc.). */
    @Transient
    val audioProcessor: AudioProcessor? = null,
) {
    /** Returns a sanitized copy with clamped/validated values. */
    fun sanitized(): StreamingConfig = copy(
        videoBitrateKbps = videoBitrateKbps.coerceIn(500, 20_000),
        fps = fps.coerceIn(15, 60),
        width = width.coerceIn(320, 3840).let { if (it % 2 == 0) it else it - 1 },
        height = height.coerceIn(180, 2160).let { if (it % 2 == 0) it else it - 1 },
        keyframeIntervalSeconds = keyframeIntervalSeconds.coerceIn(1, 10),
        audioBitrateKbps = audioBitrateKbps.coerceIn(64, 320),
        audioSampleRate = audioSampleRate.coerceIn(8_000, 48_000),
        audioChannelCount = audioChannelCount.coerceIn(1, 2),
        connectionTimeoutMs = connectionTimeoutMs.coerceIn(1_000, 60_000),
        socketTimeoutMs = socketTimeoutMs.coerceIn(1_000, 30_000),
    )

    /** Returns the full RTMP URL including stream key. */
    fun fullRtmpUrl(): String {
        return if (serverUrl.endsWith("/")) "$serverUrl$streamKey" else "$serverUrl/$streamKey"
    }

    /** Validates that the config has minimum required fields. */
    fun isValid(): Boolean {
        return serverUrl.isNotBlank() && streamKey.isNotBlank() &&
               width > 0 && height > 0 && fps > 0 && videoBitrateKbps > 0
    }
}

/** Supported video codecs for streaming. */
@Serializable
enum class VideoCodec {
    /** H.264 Baseline profile — widest compatibility. */
    H264_BASELINE,
    /** H.264 Main profile — better quality at same bitrate. */
    H264_MAIN,
    /** H.264 High profile — best quality, less device support. */
    H264_HIGH,
    /** HEVC Main profile — requires API 24+ and device support. */
    HEVC_MAIN,
}

/** Streaming protocol type. */
@Serializable
enum class StreamingProtocol {
    RTMP,
    RTMPS,
    SRT,
    SRTS,
}