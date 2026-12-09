package com.vanta.live.streaming

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface for streaming protocol implementations (RTMP, SRT, etc.).
 *
 * Implementations handle the low-level protocol details: handshake,
 * chunking, flow control, and reconnection logic.
 *
 * The engine is stateless between sessions — a new instance should be
 * created for each streaming session.
 */
interface StreamingEngine {

    /** The protocol this engine implements. */
    val protocol: StreamingProtocol

    /**
     * Starts the streaming session.
     *
     * @param config Streaming configuration (validated and sanitized).
     * @param videoSource Channel of encoded video frames (H.264/HEVC annex-B NAL units).
     * @param audioSource Channel of encoded audio frames (AAC ADTS frames).
     * @return StateFlow emitting [StreamHealth] updates.
     * @throws StreamingException if connection fails or handshake fails.
     */
    fun start(
        config: StreamingConfig,
        videoSource: ReceiveChannel<EncodedFrame>,
        audioSource: ReceiveChannel<EncodedFrame>,
    ): StateFlow<StreamHealth>

    /**
     * Stops the streaming session gracefully.
     *
     * Flushes pending data, sends FCUnpublish (RTMP) or closes SRT socket,
     * then closes the underlying socket.
     */
    suspend fun stop()

    /**
     * Sends a video frame immediately (bypassing the channel).
     *
     * Used for keyframe requests or when the channel backpressure
     * would cause excessive latency.
     *
     * @param frame Encoded video frame (keyframe strongly recommended).
     * @return true if queued/sent, false if engine not ready.
     */
    fun sendVideo(frame: EncodedFrame): Boolean

    /**
     * Sends an audio frame immediately.
     *
     * @param frame Encoded audio frame.
     * @return true if queued/sent, false if engine not ready.
     */
    fun sendAudio(frame: EncodedFrame): Boolean

    /** Returns the latest health snapshot. */
    val health: StreamHealth

    /** Returns true if the engine is currently connected and streaming. */
    val isStreaming: Boolean
}

/**
 * An encoded media frame ready for transmission.
 *
 * Video: H.264/HEVC annex-B NAL units (one or more NALs per frame).
 * Audio: AAC ADTS frames.
 */
data class EncodedFrame(
    /** Presentation timestamp in microseconds (monotonic from session start). */
    val ptsUs: Long,
    /** Decode timestamp in microseconds (for video with B-frames). */
    val dtsUs: Long = 0,
    /** Frame payload (NAL units or ADTS frame). */
    val data: ByteArray,
    /** True if this is a keyframe (IDR for H.264, I-frame for HEVC). */
    val isKeyframe: Boolean = false,
    /** Frame type for debugging/logging. */
    val frameType: FrameType = FrameType.VIDEO,
) {
    /** Size in bytes. */
    val size: Int get() = data.size
}

/** Frame media type. */
enum class FrameType {
    VIDEO,
    AUDIO,
    METADATA,
}

/** Exception thrown by streaming engines. */
class StreamingException(
    message: String,
    cause: Throwable? = null,
    /** Whether the error is recoverable (e.g., temporary network issue). */
    val recoverable: Boolean = false,
) : Exception(message, cause)

/** Factory for creating streaming engines — allows injection in tests. */
interface StreamingEngineFactory {
    fun create(protocol: StreamingProtocol): StreamingEngine
}