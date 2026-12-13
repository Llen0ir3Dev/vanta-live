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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * RTMP implementation of [StreamingEngine].
 *
 * Handles the complete RTMP streaming pipeline:
 * - TCP/TLS connection and RTMP handshake (via RtmpClient)
 * - RTMP protocol messages: setChunkSize, windowAckSize, connect, createStream, publish
 * - Video/audio streaming via chunk protocol
 * - Ping/pong for RTT measurement
 * - Reconnection with exponential backoff
 * - Graceful shutdown (FCUnpublish, deleteStream, close)
 *
 * Uses FLV muxer internally for proper tag formatting, then chunks FLV tags over RTMP.
 */
class RtmpEngine(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: Clock = SystemClock,
) : StreamingEngine {

    private val TAG = "RtmpEngine"

    // Configuration
    private var config: StreamingConfig? = null
    private var parsedUrl: ParsedUrl? = null

    // Components
    private var rtmpClient: RtmpClient? = null
    private var flvMuxer: FlvMuxer? = null
    private val flvBuffer = ByteArrayOutputStream(64 * 1024)

    // State
    private val connected = AtomicBoolean(false)
    private val streaming = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private var transactionId = 1.0

    // Chunk stream IDs
    private var videoCsid = RtmpClient.CS_ID_VIDEO
    private var audioCsid = RtmpClient.CS_ID_AUDIO
    private var messageStreamId = 0

    // Health
    private val _health = MutableStateFlow(StreamHealth())
    override val health: StreamHealth
        get() = _health.value
    override val healthFlow: StateFlow<StreamHealth> = _health

    override val protocol = StreamingProtocol.RTMP
    override val isStreaming: Boolean
        get() = streaming.get()

    // Statistics
    private val videoFramesSent = AtomicLong(0)
    private val audioFramesSent = AtomicLong(0)
    private val videoBytesSent = AtomicLong(0)
    private val audioBytesSent = AtomicLong(0)
    private val sessionStartTime = AtomicLong(0)
    private val lastPingTime = AtomicLong(0)
    private val lastRttMs = AtomicLong(0)

    // Background jobs
    private var receiverJob: Job? = null
    private var pingJob: Job? = null
    private var statsJob: Job? = null

    override fun start(
        config: StreamingConfig,
        videoSource: ReceiveChannel<EncodedFrame>,
        audioSource: ReceiveChannel<EncodedFrame>,
    ): StateFlow<StreamHealth> {
        this.config = config.sanitized()
        this.parsedUrl = parseRtmpUrl(this.config!!.fullRtmpUrl())!!
        sessionStartTime.set(clock.currentTimeMillis())

        // Initialize components
        rtmpClient = RtmpClient(
            host = parsedUrl!!.host,
            port = parsedUrl!!.port,
            useSSL = parsedUrl!!.protocol == StreamingProtocol.RTMPS,
            scope = scope,
            connectionTimeoutMs = config.connectionTimeoutMs,
            socketTimeoutMs = config.socketTimeoutMs,
        )

        flvMuxer = FlvMuxer(
            output = flvBuffer,
            width = config.width,
            height = config.height,
            videoBitrateKbps = config.videoBitrateKbps,
            audioBitrateKbps = config.audioBitrateKbps,
            fps = config.fps,
            audioSampleRate = config.audioSampleRate,
            audioChannelCount = config.audioChannelCount,
        )

        // Start connection sequence
        scope.launch {
            connectAndPublish(videoSource, audioSource)
        }

        return _health
    }

    override suspend fun stop() {
        closed.set(true)
        streaming.set(false)

        // Stop background jobs
        receiverJob?.cancel()
        pingJob?.cancel()
        statsJob?.cancel()

        // Graceful RTMP shutdown
        if (connected.get()) {
            try {
                sendFCUnpublish()
                sendDeleteStream()
                sendCloseStream()
            } catch (e: Exception) {
                Log.w(TAG, "Error during graceful shutdown", e)
            }
        }

        rtmpClient?.close()
        rtmpClient = null
        flvMuxer = null
        flvBuffer.reset()

        connected.set(false)
        _health.value = StreamHealth().copy(connectionState = ConnectionState.DISCONNECTED)
    }

    override fun sendVideo(frame: EncodedFrame): Boolean {
        if (!streaming.get() || frame.data.isEmpty()) return false

        try {
            // Write to FLV muxer
            flvMuxer?.writeVideoTag(frame.data, frame.ptsUs, frame.isKeyframe, false)
            flvMuxer?.flush()

            // Send FLV tag via RTMP
            scope.launch { sendFlvTag(RtmpClient.MSG_TYPE_VIDEO.toByte(), videoCsid) }

            videoFramesSent.incrementAndGet()
            videoBytesSent.addAndGet(frame.size.toLong())
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send video frame", e)
            return false
        }
    }

    override fun sendAudio(frame: EncodedFrame): Boolean {
        if (!streaming.get() || frame.data.isEmpty()) return false

        try {
            flvMuxer?.writeAudioTag(frame.data, frame.ptsUs, false)
            flvMuxer?.flush()

            scope.launch { sendFlvTag(RtmpClient.MSG_TYPE_AUDIO.toByte(), audioCsid) }

            audioFramesSent.incrementAndGet()
            audioBytesSent.addAndGet(frame.size.toLong())
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send audio frame", e)
            return false
        }
    }

    override fun requestKeyframe() {
        // RTMP doesn't have a direct keyframe request mechanism
        // This would typically be handled by the encoder
    }

    // Private implementation

    private suspend fun connectAndPublish(
        videoSource: ReceiveChannel<EncodedFrame>,
        audioSource: ReceiveChannel<EncodedFrame>,
    ) {
        _health.value = _health.value.copy(connectionState = ConnectionState.CONNECTING)

        // 1. Connect TCP + RTMP handshake
        val connectResult = rtmpClient!!.connect()
        if (connectResult.isFailure) {
            handleConnectionFailure(connectResult.exceptionOrNull()!!)
            return
        }

        _health.value = _health.value.copy(connectionState = ConnectionState.HANDSHAKING)

        // 2. Set chunk size
        rtmpClient!!.setChunkSize(RtmpClient.CS_ID_PROTOCOL, 4096)

        // 3. Set window acknowledgement size
        rtmpClient!!.setWindowAckSize(2500000)

        // 4. Set peer bandwidth
        rtmpClient!!.setPeerBandwidth(2500000, 2)

        // 5. Send connect command
        val connectResult2 = sendConnectCommand()
        if (connectResult2.isFailure) {
            handleConnectionFailure(connectResult2.exceptionOrNull()!!)
            return
        }

        // 6. Wait for _result (connection success)
        val connectSuccess = waitForConnectResult()
        if (!connectSuccess) {
            handleConnectionFailure(IOException("Connect command failed"))
            return
        }

        connected.set(true)

        // 7. Create stream
        val createStreamResult = sendCreateStreamCommand()
        if (createStreamResult.isFailure) {
            handleConnectionFailure(createStreamResult.exceptionOrNull()!!)
            return
        }

        // 8. Wait for createStream result (gives us messageStreamId)
        val streamCreated = waitForCreateStreamResult()
        if (!streamCreated) {
            handleConnectionFailure(IOException("CreateStream failed"))
            return
        }

        // 9. Publish stream
        val publishResult = sendPublishCommand(parsedUrl!!.streamKey)
        if (publishResult.isFailure) {
            handleConnectionFailure(publishResult.exceptionOrNull()!!)
            return
        }

        // 10. Wait for onStatus (publish success)
        val publishSuccess = waitForPublishResult()
        if (!publishSuccess) {
            handleConnectionFailure(IOException("Publish failed"))
            return
        }

        streaming.set(true)
        _health.value = _health.value.copy(connectionState = ConnectionState.CONNECTED)

        // Start background tasks
        receiverJob = scope.launch { messageReceiverLoop() }
        pingJob = scope.launch { pingLoop() }
        statsJob = scope.launch { statsLoop() }

        // Start frame processing
        scope.launch { processVideoFrames(videoSource) }
        scope.launch { processAudioFrames(audioSource) }
    }

    private suspend fun sendConnectCommand(): Result<Unit> {
        val txId = nextTransactionId()
        val commandObject = mapOf(
            "app" to parsedUrl!!.app,
            "type" to "nonprivate",
            "flashVer" to "VANTA Live/1.0",
            "tcUrl" to "rtmp://${parsedUrl!!.host}:${parsedUrl!!.port}/${parsedUrl!!.app}",
        )

        return rtmpClient!!.sendCommand("connect", txId, commandObject, emptyArray())
    }

    private suspend fun waitForConnectResult(): Boolean {
        val receiver = rtmpClient!!.receive()
        val timeout = config!!.connectionTimeoutMs

        return withContext(Dispatchers.IO) {
            var result = false
            val timeoutResult = kotlinx.coroutines.withTimeoutOrNull(timeout.toLong()) {
                var localResult = false
                for (msgResult in receiver) {
                    if (msgResult.isFailure) {
                        localResult = false
                        break
                    }

                    val msg = msgResult.getOrThrow()
                    if (msg.messageType.toInt() == RtmpClient.MSG_TYPE_COMMAND_AMF0) {
                        val decoder = Amf0Decoder(byteBufferToByteArray(msg.payload))
                        val commandName = decoder.readString() ?: ""
                        if (commandName == "_result") {
                            val respTxId = decoder.readNumber()
                            if (respTxId == transactionId - 1) { // Last sent
                                localResult = true
                                break
                            }
                        } else if (commandName == "_error") {
                            localResult = false
                            break
                        }
                    }
                }
                localResult
            }
            if (timeoutResult == null) result else timeoutResult!!
        }
    }

    private suspend fun sendCreateStreamCommand(): Result<Unit> {
        val txId = nextTransactionId()
        return rtmpClient!!.sendCommand("createStream", txId, null, emptyArray())
    }

    private suspend fun waitForCreateStreamResult(): Boolean {
        val receiver = rtmpClient!!.receive()
        val timeout = config!!.connectionTimeoutMs

        return withContext(Dispatchers.IO) {
            var result = false
            val timeoutResult = kotlinx.coroutines.withTimeoutOrNull(timeout.toLong()) {
                var localResult = false
                for (msgResult in receiver) {
                    if (msgResult.isFailure) {
                        localResult = false
                        break
                    }

                    val msg = msgResult.getOrThrow()
                    if (msg.messageType.toInt() == RtmpClient.MSG_TYPE_COMMAND_AMF0) {
                        val decoder = Amf0Decoder(byteBufferToByteArray(msg.payload))
                        val commandName = decoder.readString() ?: ""
                        if (commandName == "_result") {
                            val respTxId = decoder.readNumber()
                            if (respTxId == transactionId - 1) {
                                // Read stream ID
                                messageStreamId = decoder.readNumber().toInt()
                                localResult = true
                                break
                            }
                        } else if (commandName == "_error") {
                            localResult = false
                            break
                        }
                    }
                }
                localResult
            }
            if (timeoutResult == null) result else timeoutResult!!
        }
    }

    private suspend fun sendPublishCommand(streamKey: String): Result<Unit> {
        val txId = nextTransactionId()
        return rtmpClient!!.sendCommand("publish", txId, null, arrayOf(streamKey, "live"))
    }

    private suspend fun waitForPublishResult(): Boolean {
        val receiver = rtmpClient!!.receive()
        val timeout = config!!.connectionTimeoutMs

        return withContext(Dispatchers.IO) {
            var result = false
            val timeoutResult = kotlinx.coroutines.withTimeoutOrNull(timeout.toLong()) {
                var localResult = false
                for (msgResult in receiver) {
                    if (msgResult.isFailure) {
                        localResult = false
                        break
                    }

                    val msg = msgResult.getOrThrow()
                    if (msg.messageType.toInt() == RtmpClient.MSG_TYPE_COMMAND_AMF0) {
                        val decoder = Amf0Decoder(byteBufferToByteArray(msg.payload))
                        val commandName = decoder.readString() ?: ""
                        if (commandName == "onStatus") {
                            decoder.readNumber() // transaction ID (0)
                            decoder.readNull() // command object (null)
                            val info = decoder.readObject() ?: emptyMap()
                            val code = info["code"] as? String ?: ""
                            if (code == "NetStream.Publish.Start") {
                                localResult = true
                                break
                            } else if (code.startsWith("NetStream.Publish.")) {
                                localResult = false
                                break
                            }
                        } else if (commandName == "_error") {
                            localResult = false
                            break
                        }
                    }
                }
                localResult
            }
            if (timeoutResult == null) result else timeoutResult!!
        }
    }

    private suspend fun sendFCUnpublish() {
        val txId = nextTransactionId()
        rtmpClient!!.sendCommand("FCUnpublish", txId, null, arrayOf(parsedUrl!!.streamKey))
    }

    private suspend fun sendDeleteStream() {
        val txId = nextTransactionId()
        rtmpClient!!.sendCommand("deleteStream", txId, null, arrayOf(messageStreamId.toDouble()))
    }

    private suspend fun sendCloseStream() {
        val txId = nextTransactionId()
        rtmpClient!!.sendCommand("closeStream", txId, null, emptyArray())
    }

    private suspend fun messageReceiverLoop() {
        val receiver = rtmpClient!!.receive()

        for (msgResult in receiver) {
            if (closed.get()) break
            if (msgResult.isFailure) {
                handleConnectionFailure(msgResult.exceptionOrNull()!!)
                break
            }

            val msg = msgResult.getOrThrow()
            handleIncomingMessage(msg)
        }
    }

    private fun handleIncomingMessage(msg: RtmpClient.RtmpMessage) {
        val msgType = msg.messageType.toInt()
        when (msgType) {
            RtmpClient.MSG_TYPE_WINDOW_ACK_SIZE -> {
                // Server tells us its window size
            }
            RtmpClient.MSG_TYPE_SET_PEER_BW -> {
                // Server tells us peer bandwidth
            }
            RtmpClient.MSG_TYPE_USER_CONTROL -> {
                handleUserControl(msg.payload)
            }
            RtmpClient.MSG_TYPE_COMMAND_AMF0 -> {
                handleCommandMessage(msg.payload)
            }
            RtmpClient.MSG_TYPE_ACK -> {
                // Acknowledgement from server
            }
            else -> {
                Log.v(TAG, "Unhandled message type: ${msg.messageType}")
            }
        }
    }

    private fun handleUserControl(payload: ByteBuffer) {
        val eventType = payload.getShort().toInt()
        when (eventType) {
            0 -> { // StreamBegin
            }
            1 -> { // StreamEOF
            }
            2 -> { // StreamDry
            }
            3 -> { // SetBufferLength
            }
            4 -> { // StreamIsRecorded
            }
            6 -> { // PingRequest
                val timestamp = payload.getInt()
                // Respond with pong
                scope.launch { rtmpClient?.sendUserControl(7.toShort(), timestamp) }
            }
            7 -> { // PongResponse
                val timestamp = payload.getInt()
                val rtt = (clock.currentTimeMillis() - timestamp).toInt()
                lastRttMs.set(rtt.toLong())
                _health.value = _health.value.copy(rttMs = rtt)
            }
        }
    }

    private fun handleCommandMessage(payload: ByteBuffer) {
        val decoder = Amf0Decoder(byteBufferToByteArray(payload))
        val commandName = decoder.readString() ?: ""

        when (commandName) {
            "onStatus" -> {
                decoder.readNumber() // transaction ID
                decoder.readNull() // command object
                val info = decoder.readObject() ?: emptyMap()
                val code = info["code"] as? String ?: ""
                val level = info["level"] as? String ?: ""

                Log.d(TAG, "onStatus: $code ($level)")

                when (code) {
                    "NetStream.Play.StreamNotFound" -> {
                        // Stream not found - might be okay for publishing
                    }
                    "NetStream.Publish.BadName" -> {
                        handleConnectionFailure(IOException("Stream key already in use"))
                    }
                    "NetConnection.Connect.Rejected" -> {
                        handleConnectionFailure(IOException("Connection rejected: ${info["description"]}"))
                    }
                }
            }
            "_result", "_error" -> {
                // Handled by waiting functions
            }
            "onBWDone" -> {
                // Bandwidth check done
            }
            else -> {
                Log.v(TAG, "Unhandled command: $commandName")
            }
        }
    }

    private suspend fun processVideoFrames(source: ReceiveChannel<EncodedFrame>) {
        for (frame in source) {
            if (closed.get() || !streaming.get()) break

            // Write codec config on first keyframe
            if (frame.isKeyframe && flvMuxer!!.getStats().videoFramesWritten == 0L) {
                // We need to extract SPS/PPS from the frame
                // For now, assume the first keyframe contains them
                flvMuxer!!.writeVideoTag(frame.data, frame.ptsUs, true, true)
                flvMuxer!!.writeMetadata()
                flvMuxer!!.flush()
                sendFlvTag(RtmpClient.MSG_TYPE_VIDEO.toByte(), videoCsid)
            }

            sendVideo(frame)
        }
    }

    private suspend fun processAudioFrames(source: ReceiveChannel<EncodedFrame>) {
        for (frame in source) {
            if (closed.get() || !streaming.get()) break

            // Write audio config on first frame
            if (flvMuxer!!.getStats().audioFramesWritten == 0L) {
                flvMuxer!!.writeAudioTag(frame.data, frame.ptsUs, true)
                flvMuxer!!.flush()
                sendFlvTag(RtmpClient.MSG_TYPE_AUDIO.toByte(), audioCsid)
            }

            sendAudio(frame)
        }
    }

    private suspend fun sendFlvTag(messageType: Byte, csid: Int) {
        val data = flvBuffer.toByteArray()
        if (data.isEmpty()) return

        flvBuffer.reset()

        val payload = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        val timestamp = (clock.currentTimeMillis() - sessionStartTime.get()).toInt()

        rtmpClient!!.sendChunk(
            chunkStreamId = csid,
            timestamp = timestamp,
            messageType = messageType,
            messageStreamId = messageStreamId,
            payload = payload,
        )
    }

    private suspend fun pingLoop() {
        while (!closed.get() && connected.get()) {
            kotlinx.coroutines.delay(5000) // Ping every 5 seconds

            if (closed.get()) break

            val timestamp = clock.currentTimeMillis()
            lastPingTime.set(timestamp)
            rtmpClient?.sendUserControl(6.toShort(), timestamp.toInt()) // Ping request
        }
    }

    private suspend fun statsLoop() {
        while (!closed.get() && streaming.get()) {
            kotlinx.coroutines.delay(1000)

            val elapsed = clock.currentTimeMillis() - sessionStartTime.get()
            val videoBitrate = if (elapsed > 0L) (videoBytesSent.get() * 8 / (elapsed / 1000)).toInt() else 0
            val audioBitrate = if (elapsed > 0L) (audioBytesSent.get() * 8 / (elapsed / 1000)).toInt() else 0
            val fps = if (elapsed > 0L) (videoFramesSent.get() * 1000 / elapsed).toInt() else 0

            _health.value = _health.value.copy(
                videoBitrateKbps = videoBitrate,
                audioBitrateKbps = audioBitrate,
                fps = fps,
                totalFramesSent = videoFramesSent.get() + audioFramesSent.get(),
                rttMs = lastRttMs.get().toInt(),
            )
        }
    }

    private fun handleConnectionFailure(e: Throwable) {
        Log.e(TAG, "Connection failed", e)
        connected.set(false)
        streaming.set(false)

        _health.value = _health.value.copy(
            connectionState = ConnectionState.ERROR,
            statusMessage = e.message ?: "Connection failed",
        )

        // Schedule reconnect if not closed
        if (!closed.get()) {
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        scope.launch {
            var attempt = 0
            val maxAttempts = 10
            val baseDelay = 1000L
            val maxDelay = 30_000L

            while (!closed.get() && attempt < maxAttempts) {
                _health.value = _health.value.copy(
                    connectionState = ConnectionState.RECONNECTING,
                    statusMessage = "Reconnecting... (attempt ${attempt + 1})",
                )

                val delay = kotlin.math.min(baseDelay * (2L shl attempt), maxDelay)
                kotlinx.coroutines.delay(delay)

                if (closed.get()) break

                // Re-run connection sequence
                connectAndPublish(Channel(1), Channel(1)) // Dummy channels - will be replaced
                attempt++
            }

            if (!closed.get()) {
                _health.value = _health.value.copy(
                    connectionState = ConnectionState.ERROR,
                    statusMessage = "Max reconnect attempts reached",
                )
            }
        }
    }

    private fun nextTransactionId(): Double {
        return transactionId++
    }

    private fun byteBufferToByteArray(buffer: ByteBuffer): ByteArray {
        val array = ByteArray(buffer.remaining())
        buffer.duplicate().get(array)
        return array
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
        interface Clock {
            fun currentTimeMillis(): Long
            fun uptimeMillis(): Long
        }

        object SystemClock : Clock {
            override fun currentTimeMillis() = System.currentTimeMillis()
            override fun uptimeMillis() = android.os.SystemClock.uptimeMillis()
        }
    }
}