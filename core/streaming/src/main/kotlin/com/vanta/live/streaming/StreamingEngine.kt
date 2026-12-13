package com.vanta.live.streaming

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface for streaming protocol implementations (RTMP today, SRT later).
 *
 * Implementations own the transport, chunking/muxing and the health flow. A
 * new engine instance is created for each connection attempt; [start] may be
 * called once per instance.
 */
interface StreamingEngine {

    /** The protocol this engine implements. */
    val protocol: StreamingProtocol

    /**
     * Connects and starts publishing.
     *
     * Suspends until the server has acknowledged `publish` (RTMP) or the
     * protocol-specific handshake has completed. On failure a
     * [StreamingException] is thrown and the engine has released its socket.
     *
     * @param config Validated streaming configuration.
     * @param videoSource Encoded H.264/HEVC frames (Annex-B or length-prefixed).
     * @param audioSource Encoded AAC frames (raw AAC or ADTS).
     * @return A [StateFlow] of health snapshots. It starts at CONNECTING and
     *         ends at DISCONNECTED/ERROR when the engine stops.
     */
    fun start(
        config: StreamingConfig,
        videoSource: ReceiveChannel<EncodedFrame>,
        audioSource: ReceiveChannel<EncodedFrame>,
    ): StateFlow<StreamHealth>

    /**
     * Disconnects gracefully (RTMP `FCUnpublish`/`deleteStream` + socket close).
     * Idempotent and safe to call from any coroutine.
     */
    suspend fun stop()

    /**
     * Queues a video frame immediately, bypassing the source channel.
     *
     * Used for keyframe requests or low-latency injection. Returns false when
     * the engine is not ready or its bounded queue is full.
     */
    fun sendVideo(frame: EncodedFrame): Boolean

    /** Queues an audio frame immediately. Returns false when the queue is full. */
    fun sendAudio(frame: EncodedFrame): Boolean

    /** Latest health snapshot. */
    val health: StreamHealth

    /** Observable health updates. */
    val healthFlow: StateFlow<StreamHealth>

    /** True while the transport is connected and media is being accepted. */
    val isStreaming: Boolean

    /** Asks the host app to force a keyframe on the video encoder. */
    fun requestKeyframe()
}

/**
 * An encoded media frame ready for transmission.
 *
 * Video: H.264/HEVC bitstream, either Annex-B start-code delimited or
 * length-prefixed (AVCC). Audio: raw AAC payload or an ADTS frame.
 */
data class EncodedFrame(
    /** Presentation timestamp in microseconds (monotonic from session start). */
    val ptsUs: Long,
    /** Decode timestamp in microseconds (for video with B-frames). */
    val dtsUs: Long = 0,
    /** Frame payload (NAL units or AAC frame). */
    val data: ByteArray,
    /** True if this is a keyframe (IDR for H.264, I-frame for HEVC). */
    val isKeyframe: Boolean = false,
    /** Frame media type. */
    val frameType: FrameType = FrameType.VIDEO,
    /** True for an AVC/AAC codec-configuration frame (sequence header). */
    val isCodecConfig: Boolean = false,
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

/**
 * Error taxonomy for streaming.
 *
 * [recoverable] drives the reconnect policy: transient network/protocol errors
 * are retried with backoff, while invalid configuration or unsupported
 * protocol errors are terminal.
 */
class StreamingException(
    message: String,
    cause: Throwable? = null,
    val recoverable: Boolean = false,
) : Exception(message, cause)

/** Factory for creating streaming engines — allows injection in tests. */
interface StreamingEngineFactory {
    fun create(protocol: StreamingProtocol): StreamingEngine
}

/**
 * Default factory. RTMP and RTMPS share the same engine; SRT is not
 * implemented by this module yet and fails fast rather than pretending.
 */
class RtmpStreamingEngineFactory : StreamingEngineFactory {
    override fun create(protocol: StreamingProtocol): StreamingEngine = when (protocol) {
        StreamingProtocol.RTMP,
        StreamingProtocol.RTMPS,
        -> RtmpEngine()
        else -> throw StreamingException(
            message = "Protocol $protocol is not supported by :core:streaming yet",
            recoverable = false,
        )
    }
}
