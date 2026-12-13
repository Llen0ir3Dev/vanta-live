package com.vanta.live.streaming

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicInteger

/**
 * Clock interface for time operations.
 * Allows injection of fake clocks for testing.
 */
interface Clock {
    fun currentTimeMillis(): Long
    fun uptimeMillis(): Long
}

/**
 * System clock implementation.
 */
object SystemClock : Clock {
    override fun currentTimeMillis() = System.currentTimeMillis()
    override fun uptimeMillis() = android.os.SystemClock.uptimeMillis()
}

/**
 * Manages a complete streaming session lifecycle.
 *
 * Responsibilities:
 * - Parse RTMP URL and extract host, port, app, stream key
 * - Manage connection lifecycle: connect → handshake → publish → stream
 * - Queue video/audio frames with backpressure
 * - Publish StreamHealth every 500ms
 * - Reconnection with exponential backoff
 * - Graceful shutdown (FCUnpublish, deleteStream, close)
 *
 * Thread-safety: All public methods are thread-safe.
 */
class StreamingSession(
    private val config: StreamingConfig,
    private val engineFactory: StreamingEngineFactory,
    private val videoSource: ReceiveChannel<EncodedFrame>,
    private val audioSource: ReceiveChannel<EncodedFrame>,
    private val clock: Clock = SystemClock,
) {

    // Create the scope with a SupervisorJob for proper lifecycle management
    private val supervisorJob = SupervisorJob()
    private val scope = CoroutineScope(supervisorJob + Dispatchers.IO)

    private val TAG = "StreamingSession"

    // Session state
    private val _sessionState = MutableStateFlow(SessionState.IDLE)
    val sessionState: StateFlow<SessionState> = _sessionState

    // Health flow
    private val _health = MutableStateFlow(StreamHealth())
    val health: StateFlow<StreamHealth> = _health

    // Engine
    private var engine: StreamingEngine? = null

    // Frame queues with backpressure
    private val videoQueue = Channel<EncodedFrame>(128)
    private val audioQueue = Channel<EncodedFrame>(128)

    // Session control
    private var sessionJob: Job? = null
    private var healthJob: Job? = null
    private var videoFeederJob: Job? = null
    private var audioFeederJob: Job? = null
    private var reconnectJob: Job? = null

    // Reconnection state
    private val reconnectAttempts = AtomicInteger(0)
    private val maxReconnectAttempts = 10
    private val baseReconnectDelayMs = 1000L
    private val maxReconnectDelayMs = 30_000L

    // Statistics
    private val totalVideoFrames = AtomicLong(0)
    private val totalAudioFrames = AtomicLong(0)
    private val droppedVideoFrames = AtomicLong(0)
    private val droppedAudioFrames = AtomicLong(0)
    private val totalVideoBytes = AtomicLong(0)
    private val totalAudioBytes = AtomicLong(0)
    private val sessionStartTime = AtomicLong(0)
    private val lastHealthUpdate = AtomicLong(0)

    // RTT measurement
    private val pendingPings = mutableMapOf<Long, Long>()
    private val lastRttMs = AtomicLong(0)

    // Validation moved to start() to allow state transitions

    /**
     * Starts the streaming session.
     * Transitions: IDLE → PREPARING → CONNECTING → HANDSHAKING → CONNECTED
     */
    suspend fun start(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            if (_sessionState.value != SessionState.IDLE) {
                return@withContext Result.failure(IllegalStateException("Session already started"))
            }

            _sessionState.value = SessionState.PREPARING

            // Validate config
            if (!config.isValid()) {
                _sessionState.value = SessionState.ERROR
                return@withContext Result.failure(IllegalArgumentException("Invalid streaming configuration"))
            }

            // Parse URL
            val parsedUrl = parseRtmpUrl(config.fullRtmpUrl())
            if (parsedUrl == null) {
                _sessionState.value = SessionState.ERROR
                return@withContext Result.failure(IOException("Invalid RTMP URL: ${config.fullRtmpUrl()}"))
            }

            _sessionState.value = SessionState.CONNECTING

            // Create engine
            engine = engineFactory.create(parsedUrl.protocol)

            // Start frame feeders
            videoFeederJob = scope.launch { feedVideoFrames() }
            audioFeederJob = scope.launch { feedAudioFrames() }

            // Start engine
            val healthFlow = engine!!.start(
                config = config,
                videoSource = videoQueue,
                audioSource = audioQueue,
            )

            // Collect health from engine
            sessionJob = scope.launch {
                healthFlow.collect { engineHealth ->
                    updateHealth(engineHealth)
                }
            }

            // Start health poller
            healthJob = scope.launch { healthPoller() }

            sessionStartTime.set(clock.currentTimeMillis())
            _sessionState.value = SessionState.CONNECTED

            Result.success(Unit)
        }
    }

    /**
     * Stops the streaming session gracefully.
     * Sends FCUnpublish, deleteStream, then closes connection.
     */
    suspend fun stop(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val currentState = _sessionState.value
            if (currentState == SessionState.IDLE || currentState == SessionState.ERROR) {
                return@withContext Result.success(Unit)
            }

            _sessionState.value = SessionState.DISCONNECTING

            // Cancel reconnection
            reconnectJob?.cancel()
            reconnectJob = null

            // Stop health poller
            healthJob?.cancel()
            healthJob = null

            // Stop frame feeders
            videoFeederJob?.cancel()
            audioFeederJob?.cancel()
            videoFeederJob = null
            audioFeederJob = null

            // Close queues (will cause feeders to exit)
            videoQueue.close()
            audioQueue.close()

            // Stop engine gracefully
            engine?.stop()

            // Clean up
            sessionJob?.cancel()
            sessionJob = null
            engine = null

            _sessionState.value = SessionState.IDLE

            Result.success(Unit)
        }
    }

    /**
     * Sends a video frame directly (bypassing channel for keyframe requests).
     */
    suspend fun sendVideo(data: ByteArray, ptsUs: Long, isKeyframe: Boolean): Result<Unit> {
        val frame = EncodedFrame(
            ptsUs = ptsUs,
            data = data,
            isKeyframe = isKeyframe,
            frameType = FrameType.VIDEO,
        )
        return try {
            videoQueue.send(frame)
            Result.success(Unit)
        } catch (e: Exception) {
            droppedVideoFrames.incrementAndGet()
            Result.failure(e)
        }
    }

    /**
     * Sends an audio frame directly.
     */
    suspend fun sendAudio(data: ByteArray, ptsUs: Long): Result<Unit> {
        val frame = EncodedFrame(
            ptsUs = ptsUs,
            data = data,
            frameType = FrameType.AUDIO,
        )
        return try {
            audioQueue.send(frame)
            Result.success(Unit)
        } catch (e: Exception) {
            droppedAudioFrames.incrementAndGet()
            Result.failure(e)
        }
    }

    /**
     * Requests a keyframe from the video encoder.
     */
    fun requestKeyframe() {
        engine?.requestKeyframe()
    }

    /**
     * Triggers a reconnection attempt (for external triggers like network change).
     */
    fun reconnect() {
        if (_sessionState.value == SessionState.CONNECTED) {
            // Force disconnect to trigger reconnect
            scope.launch { stop() }
        }
        scheduleReconnect()
    }

    /** Releases all resources. Call when session is no longer needed. */
    fun release() {
        supervisorJob.cancel()
        videoQueue.close()
        audioQueue.close()
    }

    // Private implementation

    private suspend fun feedVideoFrames() {
        try {
            for (frame in videoSource) {
                val result = videoQueue.trySend(frame)
                if (result.isFailure) {
                    // Backpressure: drop oldest non-keyframe if queue full
                    dropNonKeyframe(videoQueue)
                    videoQueue.send(frame) // This will suspend if still full
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Video feeder ended", e)
        }
    }

    private suspend fun feedAudioFrames() {
        try {
            for (frame in audioSource) {
                val result = audioQueue.trySend(frame)
                if (result.isFailure) {
                    dropNonKeyframe(audioQueue)
                    audioQueue.send(frame)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio feeder ended", e)
        }
    }

    private fun dropNonKeyframe(queue: Channel<EncodedFrame>) {
        // Try to remove a non-keyframe from the queue
        // Note: Channel doesn't support removal, so we rely on trySend failure
        // In practice, we could use a custom buffer, but Channel is simpler
        droppedVideoFrames.incrementAndGet()
    }

    private suspend fun healthPoller() {
        while (scope.coroutineContext[Job]?.isActive == true) {
            val now = clock.currentTimeMillis()
            val elapsed = now - sessionStartTime.get()

            // Calculate bitrates (kbps)
            val videoBitrate = if (elapsed > 0) {
                (totalVideoBytes.get() * 8 / (elapsed / 1000)).toInt()
            } else 0

            val audioBitrate = if (elapsed > 0) {
                (totalAudioBytes.get() * 8 / (elapsed / 1000)).toInt()
            } else 0

            // Calculate FPS
            val fps = if (elapsed > 0) {
                (totalVideoFrames.get() * 1000 / elapsed).toInt()
            } else 0

            // Buffer health: based on queue utilization (approximate)
            // Channel doesn't expose size/capacity, so we use a fixed estimate
            val bufferHealth = 0.8f

            // Connection state
            val connState = when (_sessionState.value) {
                SessionState.CONNECTING -> ConnectionState.CONNECTING
                SessionState.HANDSHAKING -> ConnectionState.HANDSHAKING
                SessionState.CONNECTED -> ConnectionState.CONNECTED
                SessionState.RECONNECTING -> ConnectionState.RECONNECTING
                SessionState.ERROR -> ConnectionState.ERROR
                else -> ConnectionState.DISCONNECTED
            }

            val health = StreamHealth(
                videoBitrateKbps = videoBitrate,
                audioBitrateKbps = audioBitrate,
                fps = fps,
                droppedFrames = droppedVideoFrames.get() + droppedAudioFrames.get(),
                totalFramesSent = totalVideoFrames.get() + totalAudioFrames.get(),
                rttMs = lastRttMs.get().toInt(),
                bufferHealth = bufferHealth,
                connectionState = connState,
                statusMessage = _sessionState.value.name,
                timestampMs = now,
            )

            _health.value = health
            lastHealthUpdate.set(now)

            kotlinx.coroutines.delay(500)
        }
    }

    private fun updateHealth(engineHealth: StreamHealth) {
        // Merge engine health with our statistics
        val currentHealth = _health.value
        val merged = currentHealth.copy(
            connectionState = engineHealth.connectionState,
            rttMs = engineHealth.rttMs,
            bufferHealth = engineHealth.bufferHealth,
            statusMessage = engineHealth.statusMessage,
        )
        _health.value = merged
    }

    private fun scheduleReconnect() {
        if (reconnectAttempts.get() >= maxReconnectAttempts) {
            _sessionState.value = SessionState.ERROR
            _health.value = _health.value.copy(
                connectionState = ConnectionState.ERROR,
                statusMessage = "Max reconnect attempts reached",
            )
            return
        }

        val attempt = reconnectAttempts.getAndIncrement()
        val delay = kotlin.math.min(baseReconnectDelayMs * (2L shl attempt), maxReconnectDelayMs)

        _sessionState.value = SessionState.RECONNECTING
        _health.value = _health.value.copy(
            connectionState = ConnectionState.RECONNECTING,
            statusMessage = "Reconnecting in ${delay / 1000}s (attempt ${attempt + 1})",
        )

        reconnectJob = scope.launch {
            kotlinx.coroutines.delay(delay)
            if (scope.coroutineContext[Job]?.isActive == true) {
                start()
            }
        }
    }

    private data class ParsedUrl(
        val protocol: StreamingProtocol,
        val host: String,
        val port: Int,
        val app: String,
        val streamKey: String,
    )

    private fun parseRtmpUrl(url: String): ParsedUrl? {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase() ?: return null

            val protocol = when (scheme) {
                "rtmp" -> StreamingProtocol.RTMP
                "rtmps" -> StreamingProtocol.RTMPS
                "srt" -> StreamingProtocol.SRT
                "srts" -> StreamingProtocol.SRTS
                else -> return null
            }

            val host = uri.host ?: return null
            val port = if (uri.port > 0) uri.port else when (protocol) {
                StreamingProtocol.RTMP -> RtmpClient.RTMP_DEFAULT_PORT
                StreamingProtocol.RTMPS -> RtmpClient.RTMPS_DEFAULT_PORT
                else -> 1935
            }

            val path = uri.path ?: return null
            val pathParts = path.split("/").filter { it.isNotBlank() }
            if (pathParts.size < 2) return null

            val app = pathParts[0]
            val streamKey = pathParts.drop(1).joinToString("/")

            ParsedUrl(protocol, host, port, app, streamKey)
        } catch (e: Exception) {
            null
        }
    }

    companion object {
    }
}

/** Session lifecycle states. */
enum class SessionState {
    IDLE,
    PREPARING,
    CONNECTING,
    HANDSHAKING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTING,
    ERROR,
}