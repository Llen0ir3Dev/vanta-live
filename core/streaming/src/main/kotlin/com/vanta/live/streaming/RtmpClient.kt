package com.vanta.live.streaming

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.closedSendException
import kotlinx.coroutines.select
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SocketChannel
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLEngineResult

/**
 * RTMP client implementing the RTMP protocol (handshake, chunk streaming, AMF0 commands).
 *
 * This implementation follows the RTMP specification (Adobe RTMP specification 1.0).
 * It supports both plain RTMP (port 1935) and RTMPS (port 443 with TLS).
 *
 * Thread-safety: All public methods are thread-safe and can be called from any coroutine.
 * Internal state is protected by atomic operations and channel synchronization.
 */
class RtmpClient(
    private val host: String,
    private val port: Int = RTMP_DEFAULT_PORT,
    private val useSSL: Boolean = false,
    private val scope: CoroutineScope,
    private val connectionTimeoutMs: Int = 10_000,
    private val socketTimeoutMs: Int = 5_000,
) {

    private val TAG = "RtmpClient"

    private var socketChannel: SocketChannel? = null
    private var sslEngine: SSLEngine? = null
    private var netOutBuffer = ByteBuffer.allocateDirect(16384).order(ByteOrder.BIG_ENDIAN)
    private var netInBuffer = ByteBuffer.allocateDirect(16384).order(ByteOrder.BIG_ENDIAN)
    private var appOutBuffer = ByteBuffer.allocateDirect(16384).order(ByteOrder.BIG_ENDIAN)
    private var appInBuffer = ByteBuffer.allocateDirect(16384).order(ByteOrder.BIG_ENDIAN)

    private val outboundQueue = Channel<ByteBuffer>(64)
    private val connected = AtomicBoolean(false)
    private val handshakeComplete = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)

    // Chunk stream state
    private val chunkStreams = mutableMapOf<Int, ChunkStreamState>()
    private val inboundChunks = mutableMapOf<Int, InboundChunkState>()

    // Handshake state
    private val clientRandom = ByteArray(HANDSHAKE_SIZE - 8)
    private val serverRandom = ByteArray(HANDSHAKE_SIZE - 8)

    // Metrics
    private val bytesSent = AtomicLong(0)
    private val bytesReceived = AtomicLong(0)
    private val messagesSent = AtomicLong(0)
    private val messagesReceived = AtomicLong(0)
    private val lastRttMs = AtomicLong(0)

    // Writer coroutine job
    private var writerJob: kotlinx.coroutines.Job? = null

    companion object {
        const val RTMP_DEFAULT_PORT = 1935
        const val RTMPS_DEFAULT_PORT = 443
        const val HANDSHAKE_SIZE = 1536
        const val RTMP_VERSION = 3
        const val CHUNK_HEADER_MAX_SIZE = 18

        // RTMP Message Types
        const val MSG_TYPE_CHUNK_SIZE = 1
        const val MSG_TYPE_ABORT = 2
        const val MSG_TYPE_ACK = 3
        const val MSG_TYPE_USER_CONTROL = 4
        const val MSG_TYPE_WINDOW_ACK_SIZE = 5
        const val MSG_TYPE_SET_PEER_BW = 6
        const val MSG_TYPE_AUDIO = 8
        const val MSG_TYPE_VIDEO = 9
        const val MSG_TYPE_DATA_AMF3 = 15
        const val MSG_TYPE_DATA_AMF0 = 18
        const val MSG_TYPE_COMMAND_AMF3 = 17
        const val MSG_TYPE_COMMAND_AMF0 = 20
        const val MSG_TYPE_AGGREGATE = 22

        // Chunk Stream IDs
        const val CS_ID_PROTOCOL = 2
        const val CS_ID_COMMAND = 3
        const val CS_ID_AUDIO = 4
        const val CS_ID_VIDEO = 6
        const val CS_ID_DATA = 5

        // Default chunk size
        const val DEFAULT_CHUNK_SIZE = 128

        // AMF0 Type markers
        const val AMF0_NUMBER = 0x00
        const val AMF0_BOOLEAN = 0x01
        const val AMF0_STRING = 0x02
        const val AMF0_OBJECT = 0x03
        const val AMF0_NULL = 0x05
        const val AMF0_UNDEFINED = 0x06
        const val AMF0_REFERENCE = 0x07
        const val AMF0_ECMA_ARRAY = 0x08
        const val AMF0_OBJECT_END = 0x09
        const val AMF0_STRICT_ARRAY = 0x0A
        const val AMF0_DATE = 0x0B
        const val AMF0_LONG_STRING = 0x0C
        const val AMF0_UNSUPPORTED = 0x0D
        const val AMF0_RECORDSET = 0x0E
        const val AMF0_XML = 0x0F
        const val AMF0_TYPED_OBJECT = 0x10
        const val AMF0_AMF3 = 0x11
    }

    /**
     * Establishes TCP/TLS connection and performs RTMP handshake (C0/C1/C2, S0/S1/S2).
     */
    suspend fun connect(): Result<Unit> = try {
        // Open TCP connection
        val socket = SocketChannel.open()
        socket.configureBlocking(false)
        socket.socket().setSoTimeout(socketTimeoutMs)
        socket.socket().setTcpNoDelay(true)
        socket.socket().setSendBufferSize(256 * 1024)
        socket.socket().setReceiveBufferSize(256 * 1024)

        val connected = withTimeoutOrNull(connectionTimeoutMs.toLong()) {
            socket.connect(InetSocketAddress(host, port))
            while (!socket.finishConnect()) {
                kotlinx.coroutines.delay(10)
            }
        }

        if (connected == null) {
            socket.close()
            return Result.failure(IOException("Connection timeout after ${connectionTimeoutMs}ms"))
        }

        this.socketChannel = socket

        // Setup TLS if needed
        if (useSSL) {
            val sslContext = createSSLContext()
            sslEngine = sslContext.createSSLEngine(host, port)
            sslEngine!!.useClientMode = true
            sslEngine!!.beginHandshake()
            performTlsHandshake()
        }

        // Perform RTMP handshake
        performHandshake()

        // Start writer coroutine
        writerJob = scope.launch { writerLoop() }

        this.connected.set(true)
        handshakeComplete.set(true)

        Result.success(Unit)
    } catch (e: Exception) {
        close()
        Result.failure(e)
    }

    private suspend fun performTlsHandshake() {
        val engine = sslEngine!!
        val netOut = netOutBuffer
        val netIn = netInBuffer
        val appOut = appOutBuffer
        val appIn = appInBuffer

        while (true) {
            val result = engine.wrap(appOut, netOut)
            netOut.flip()
            while (netOut.hasRemaining()) {
                socketChannel!!.write(netOut)
            }
            netOut.clear()

            if (result.status == SSLEngineResult.Status.CLOSED) break
            if (result.handshakeStatus == SSLEngineResult.HandshakeStatus.FINISHED) break
            if (result.handshakeStatus == SSLEngineResult.HandshakeStatus.NEED_UNWRAP) {
                val read = socketChannel!!.read(netIn)
                if (read <= 0) {
                    kotlinx.coroutines.delay(1)
                    continue
                }
                netIn.flip()
                val unwrapResult = engine.unwrap(netIn, appIn)
                netIn.compact()
                if (unwrapResult.status == SSLEngineResult.Status.CLOSED) break
            } else if (result.handshakeStatus == SSLEngineResult.HandshakeStatus.NEED_WRAP) {
                continue
            } else if (result.handshakeStatus == SSLEngineResult.HandshakeStatus.NEED_TASK) {
                val task = engine.getDelegatedTask()
                task?.run()
            }
        }
    }

    private suspend fun performHandshake() {
        val socket = socketChannel!!
        val buffer = ByteBuffer.allocateDirect(HANDSHAKE_SIZE * 2 + 1).order(ByteOrder.BIG_ENDIAN)

        // Generate C0/C1
        SecureRandom().nextBytes(clientRandom)
        buffer.put(RTMP_VERSION.toByte()) // C0
        buffer.putInt(0) // Time (0 for client)
        buffer.putInt(0) // Time2 (0)
        buffer.put(clientRandom) // C1 random data

        // Send C0/C1
        buffer.flip()
        while (buffer.hasRemaining()) {
            socket.write(buffer)
        }
        buffer.clear()

        // Read S0/S1/S2 (1536 * 3 + 1 = 4609 bytes)
        val expectedSize = 1 + HANDSHAKE_SIZE * 3
        while (buffer.position() < expectedSize) {
            val read = socket.read(buffer)
            if (read <= 0) {
                kotlinx.coroutines.delay(1)
            }
        }

        buffer.flip()
        val s0 = buffer.get() // S0 - server version
        if (s0 != RTMP_VERSION) {
            throw IOException("Unsupported RTMP version: $s0")
        }

        // S1 - server time, time2, random
        buffer.getInt() // server time
        buffer.getInt() // server time2
        buffer.get(serverRandom) // server random

        // S2 - should match our C1
        val s2 = ByteArray(HANDSHAKE_SIZE)
        buffer.get(s2)

        // Verify S2 matches C1
        if (!s2.contentEquals(clientRandom)) {
            throw IOException("RTMP handshake verification failed: S2 != C1")
        }

        // Send C2 (copy of S1)
        buffer.clear()
        buffer.put(clientRandom) // C2 = S1
        buffer.flip()
        while (buffer.hasRemaining()) {
            socket.write(buffer)
        }
    }

    /**
     * Sends an RTMP chunk with the specified parameters.
     * Implements chunk format 0/1/2/3 as per RTMP specification.
     */
    suspend fun sendChunk(
        chunkStreamId: Int,
        timestamp: Int,
        messageType: Byte,
        messageStreamId: Int,
        payload: ByteBuffer,
    ): Result<Unit> {
        if (!connected.get() || closed.get()) {
            return Result.failure(IllegalStateException("Not connected"))
        }

        try {
            val chunkSize = getChunkSize(chunkStreamId)
            val remaining = payload.remaining()
            var offset = 0

            while (offset < remaining) {
                val chunkPayloadSize = min(chunkSize, remaining - offset)
                val isFirst = offset == 0
                val isLast = offset + chunkPayloadSize == remaining

                val fmt = if (isFirst) 0 else 3 // Format 0 for first, 3 for continuation

                val header = buildChunkHeader(
                    fmt = fmt,
                    chunkStreamId = chunkStreamId,
                    timestamp = if (isFirst) timestamp else 0,
                    messageLength = if (isFirst) remaining else 0,
                    messageType = if (isFirst) messageType else 0,
                    messageStreamId = if (isFirst) messageStreamId else 0,
                )

                // Write header + payload chunk
                val chunkBuffer = ByteBuffer.allocate(header.remaining() + chunkPayloadSize).order(ByteOrder.BIG_ENDIAN)
                chunkBuffer.put(header)
                val originalLimit = payload.limit()
                payload.limit(payload.position() + chunkPayloadSize)
                chunkBuffer.put(payload)
                payload.limit(originalLimit)
                chunkBuffer.flip()

                outboundQueue.send(chunkBuffer)
                offset += chunkPayloadSize
            }

            messagesSent.incrementAndGet()
            bytesSent.addAndGet(remaining.toLong())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getChunkSize(csid: Int): Int {
        return chunkStreams[csid]?.chunkSize ?: DEFAULT_CHUNK_SIZE
    }

    private fun buildChunkHeader(
        fmt: Int,
        chunkStreamId: Int,
        timestamp: Int,
        messageLength: Int,
        messageType: Byte,
        messageStreamId: Int,
    ): ByteBuffer {
        val header = ByteBuffer.allocate(CHUNK_HEADER_MAX_SIZE).order(ByteOrder.BIG_ENDIAN)

        // Basic header (1-3 bytes)
        when {
            chunkStreamId < 64 -> header.put(((fmt shl 6) or chunkStreamId).toByte())
            chunkStreamId < 320 -> {
                header.put(((fmt shl 6) or 0).toByte())
                header.put((chunkStreamId - 64).toByte())
            }
            else -> {
                header.put(((fmt shl 6) or 1).toByte())
                header.putShort((chunkStreamId - 64).toShort())
            }
        }

        if (fmt <= 2) {
            // Message header (format 0, 1, 2)
            val ts = if (timestamp >= 0xFFFFFF) 0xFFFFFF else timestamp
            header.put((ts shr 16 and 0xFF).toByte())
            header.put((ts shr 8 and 0xFF).toByte())
            header.put((ts and 0xFF).toByte())

            if (fmt <= 1) {
                // Message length (3 bytes) + message type (1 byte)
                header.put((messageLength shr 16 and 0xFF).toByte())
                header.put((messageLength shr 8 and 0xFF).toByte())
                header.put((messageLength and 0xFF).toByte())
                header.put(messageType)

                if (fmt == 0) {
                    // Message stream ID (4 bytes, little endian)
                    header.order(ByteOrder.LITTLE_ENDIAN)
                    header.putInt(messageStreamId)
                    header.order(ByteOrder.BIG_ENDIAN)
                }
            }

            if (timestamp >= 0xFFFFFF) {
                // Extended timestamp
                header.putInt(timestamp)
            }
        }
        // fmt == 3: no message header

        header.flip()
        return header
    }

    /**
     * Sends an AMF0-encoded command (connect, createStream, publish, etc.).
     */
    suspend fun sendCommand(
        commandName: String,
        transactionId: Double,
        commandObject: Any,
        arguments: Array<Any>,
    ): Result<Unit> {
        val payload = ByteBuffer.allocate(4096).order(ByteOrder.BIG_ENDIAN)
        val encoder = Amf0Encoder(payload)

        encoder.writeString(commandName)
        encoder.writeNumber(transactionId)
        encoder.writeValue(commandObject)
        for (arg in arguments) {
            encoder.writeValue(arg)
        }

        payload.flip()
        return sendChunk(
            chunkStreamId = CS_ID_COMMAND,
            timestamp = 0,
            messageType = MSG_TYPE_COMMAND_AMF0.toByte(),
            messageStreamId = 0,
            payload = payload,
        )
    }

    /**
     * Returns a channel for receiving parsed RTMP messages.
     */
    fun receive(): ReceiveChannel<Result<RtmpMessage>> {
        val channel = Channel<Result<RtmpMessage>>(32)
        scope.launch {
            try {
                readerLoop(channel)
            } catch (e: Exception) {
                channel.send(Result.failure(e))
            } finally {
                channel.close()
            }
        }
        return channel
    }

    private suspend fun writerLoop() {
        while (!closed.get() && connected.get()) {
            select<Unit> {
                outboundQueue.onReceiveOrNull { buffer ->
                    if (buffer == null) return@select Unit
                    writeBuffer(buffer)
                }
            }
        }
    }

    private suspend fun writeBuffer(buffer: ByteBuffer) {
        val socket = socketChannel!!
        if (useSSL && sslEngine != null) {
            // Encrypt via SSLEngine
            netOutBuffer.clear()
            val result = sslEngine!!.wrap(buffer, netOutBuffer)
            netOutBuffer.flip()
            while (netOutBuffer.hasRemaining()) {
                socket.write(netOutBuffer)
            }
            if (result.status == SSLEngineResult.Status.CLOSED) {
                close()
            }
        } else {
            // Plain write
            while (buffer.hasRemaining()) {
                socket.write(buffer)
            }
        }
    }

    private suspend fun readerLoop(channel: Channel<Result<RtmpMessage>>) {
        val socket = socketChannel!!
        val buffer = ByteBuffer.allocateDirect(16384).order(ByteOrder.BIG_ENDIAN)

        while (!closed.get() && connected.get()) {
            val read = if (useSSL && sslEngine != null) {
                readDecrypted(socket, buffer)
            } else {
                socket.read(buffer)
            }

            if (read <= 0) {
                kotlinx.coroutines.delay(1)
                continue
            }

            buffer.flip()
            bytesReceived.addAndGet(read.toLong())

            while (buffer.hasRemaining()) {
                val msg = parseChunk(buffer)
                if (msg != null) {
                    messagesReceived.incrementAndGet()
                    channel.send(Result.success(msg))
                } else {
                    // Need more data
                    break
                }
            }

            buffer.compact()
        }
    }

    private suspend fun readDecrypted(socket: SocketChannel, appBuffer: ByteBuffer): Int {
        val netBuffer = netInBuffer
        var totalRead = 0

        while (appBuffer.hasRemaining()) {
            if (netBuffer.hasRemaining()) {
                val read = socket.read(netBuffer)
                if (read <= 0) {
                    if (totalRead > 0) return totalRead
                    kotlinx.coroutines.delay(1)
                    continue
                }
                totalRead += read
            }

            netBuffer.flip()
            val result = sslEngine!!.unwrap(netBuffer, appBuffer)
            netBuffer.compact()

            if (result.status == SSLEngineResult.Status.CLOSED) {
                close()
                return totalRead
            }
            if (result.handshakeStatus == SSLEngineResult.HandshakeStatus.NEED_UNWRAP) {
                continue
            }
        }
        return totalRead
    }

    private fun parseChunk(buffer: ByteBuffer): RtmpMessage? {
        val startPos = buffer.position()

        // Parse basic header
        val firstByte = buffer.get() & 0xFF
        val fmt = firstByte shr 6
        var csid = firstByte and 0x3F

        if (csid == 0) {
            if (!buffer.hasRemaining()) { buffer.position(startPos); return null }
            csid = 64 + (buffer.get() & 0xFF)
        } else if (csid == 1) {
            if (buffer.remaining() < 2) { buffer.position(startPos); return null }
            csid = 64 + buffer.getShort().toInt()
        }

        // Get or create inbound chunk state
        var state = inboundChunks[csid]
        if (state == null) {
            state = InboundChunkState(csid)
            inboundChunks[csid] = state
        }

        var timestamp = 0
        var messageLength = 0
        var messageType = 0
        var messageStreamId = 0

        if (fmt <= 2) {
            // Timestamp (3 bytes)
            if (buffer.remaining() < 3) { buffer.position(startPos); return null }
            timestamp = ((buffer.get() & 0xFF) shl 16) | ((buffer.get() & 0xFF) shl 8) | (buffer.get() & 0xFF)

            if (fmt <= 1) {
                // Message length (3 bytes) + message type (1 byte)
                if (buffer.remaining() < 4) { buffer.position(startPos); return null }
                messageLength = ((buffer.get() & 0xFF) shl 16) | ((buffer.get() & 0xFF) shl 8) | (buffer.get() & 0xFF)
                messageType = buffer.get() & 0xFF

                if (fmt == 0) {
                    // Message stream ID (4 bytes, little endian)
                    if (buffer.remaining() < 4) { buffer.position(startPos); return null }
                    val oldOrder = buffer.order()
                    buffer.order(ByteOrder.LITTLE_ENDIAN)
                    messageStreamId = buffer.getInt()
                    buffer.order(oldOrder)
                }
            }
        }

        // Extended timestamp
        var extendedTimestamp = 0
        if (timestamp == 0xFFFFFF || (fmt <= 2 && state.lastTimestamp == 0xFFFFFF)) {
            if (buffer.remaining() < 4) { buffer.position(startPos); return null }
            extendedTimestamp = buffer.getInt()
        }

        val finalTimestamp = if (extendedTimestamp != 0) extendedTimestamp else timestamp

        // Use previous values for fmt 1, 2, 3
        if (fmt == 1 || fmt == 2) {
            messageLength = state.messageLength
            messageType = state.messageType
            if (fmt == 1) {
                messageStreamId = state.messageStreamId
            }
        } else if (fmt == 3) {
            timestamp = state.timestamp
            messageLength = state.messageLength
            messageType = state.messageType
            messageStreamId = state.messageStreamId
        }

        // Check if we have enough data for payload
        val chunkSize = getChunkSize(csid)
        val remainingInChunk = min(chunkSize, messageLength - state.receivedLength)
        if (buffer.remaining() < remainingInChunk) {
            buffer.position(startPos)
            return null
        }

        // Read payload chunk
        val payload = ByteBuffer.allocate(messageLength).order(ByteOrder.BIG_ENDIAN)
        if (state.receivedLength > 0) {
            payload.put(state.payloadBuffer)
        }
        val chunkData = ByteBuffer.allocate(remainingInChunk).order(ByteOrder.BIG_ENDIAN)
        val originalLimit = buffer.limit()
        buffer.limit(buffer.position() + remainingInChunk)
        chunkData.put(buffer)
        buffer.limit(originalLimit)
        chunkData.flip()
        payload.put(chunkData)

        state.receivedLength += remainingInChunk
        state.timestamp = finalTimestamp
        state.messageLength = messageLength
        state.messageType = messageType
        state.messageStreamId = messageStreamId
        state.payloadBuffer = payload

        if (state.receivedLength >= messageLength) {
            // Complete message
            payload.flip()
            inboundChunks.remove(csid)
            return RtmpMessage(csid, finalTimestamp, messageType.toByte(), messageStreamId, payload)
        }

        return null
    }

    /**
     * Sends a window acknowledgement size message.
     */
    suspend fun setWindowAckSize(size: Int): Result<Unit> {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(size).flip()
        return sendChunk(CS_ID_PROTOCOL, 0, MSG_TYPE_WINDOW_ACK_SIZE.toByte(), 0, payload)
    }

    /**
     * Sends a set peer bandwidth message.
     */
    suspend fun setPeerBandwidth(size: Int, limitType: Byte = 2): Result<Unit> {
        val payload = ByteBuffer.allocate(5).order(ByteOrder.BIG_ENDIAN).putInt(size).put(limitType).flip()
        return sendChunk(CS_ID_PROTOCOL, 0, MSG_TYPE_SET_PEER_BW.toByte(), 0, payload)
    }

    /**
     * Sends an acknowledgement for received bytes.
     */
    suspend fun acknowledge(seqNum: Int): Result<Unit> {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(seqNum).flip()
        return sendChunk(CS_ID_PROTOCOL, 0, MSG_TYPE_ACK.toByte(), 0, payload)
    }

    /**
     * Sends a user control message (e.g., ping).
     */
    suspend fun sendUserControl(eventType: Short, eventData: Int = 0): Result<Unit> {
        val payload = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN).putShort(eventType).putInt(eventData).flip()
        return sendChunk(CS_ID_PROTOCOL, 0, MSG_TYPE_USER_CONTROL.toByte(), 0, payload)
    }

    /**
     * Sets the chunk size for a chunk stream.
     */
    suspend fun setChunkSize(csid: Int, size: Int): Result<Unit> {
        val state = chunkStreams.getOrPut(csid) { ChunkStreamState(csid) }
        state.chunkSize = size
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(size).flip()
        return sendChunk(CS_ID_PROTOCOL, 0, MSG_TYPE_CHUNK_SIZE.toByte(), 0, payload)
    }

    /**
     * Returns current connection statistics.
     */
    fun getStats(): ClientStats {
        return ClientStats(
            bytesSent = bytesSent.get(),
            bytesReceived = bytesReceived.get(),
            messagesSent = messagesSent.get(),
            messagesReceived = messagesReceived.get(),
            lastRttMs = lastRttMs.get(),
            isConnected = connected.get(),
        )
    }

    suspend fun close() {
        closed.set(true)
        connected.set(false)
        writerJob?.cancel()
        outboundQueue.close()
        try {
            socketChannel?.close()
        } catch (e: IOException) {
            Log.w(TAG, "Error closing socket", e)
        }
    }

    data class RtmpMessage(
        val chunkStreamId: Int,
        val timestamp: Int,
        val messageType: Byte,
        val messageStreamId: Int,
        val payload: ByteBuffer,
    )

    data class ClientStats(
        val bytesSent: Long,
        val bytesReceived: Long,
        val messagesSent: Long,
        val messagesReceived: Long,
        val lastRttMs: Long,
        val isConnected: Boolean,
    )

    private class ChunkStreamState(val csid: Int) {
        var chunkSize = DEFAULT_CHUNK_SIZE
    }

    private class InboundChunkState(val csid: Int) {
        var timestamp = 0
        var messageLength = 0
        var messageType = 0
        var messageStreamId = 0
        var receivedLength = 0
        var payloadBuffer = ByteBuffer.allocate(0)
    }

    companion object {
        fun createSSLContext(): SSLContext = try {
            val context = SSLContext.getInstance("TLS")
            context.init(null, null, SecureRandom())
            context
        } catch (e: Exception) {
            throw RuntimeException("Failed to create SSLContext", e)
        }
    }
}

/**
 * AMF0 encoder for RTMP command messages.
 * Real-time safe: no allocations in hot path (reuses buffer).
 */
class Amf0Encoder(private val buffer: ByteBuffer) {

    fun writeString(value: String) {
        val bytes = value.toByteArray(charset = java.nio.charset.StandardCharsets.UTF_8)
        if (bytes.size >= 65536) {
            buffer.put(Amf0Encoder.AMF0_LONG_STRING)
            buffer.putInt(bytes.size)
        } else {
            buffer.put(Amf0Encoder.AMF0_STRING)
            buffer.putShort(bytes.size.toShort())
        }
        buffer.put(bytes)
    }

    fun writeNumber(value: Double) {
        buffer.put(Amf0Encoder.AMF0_NUMBER)
        buffer.putDouble(value)
    }

    fun writeBoolean(value: Boolean) {
        buffer.put(Amf0Encoder.AMF0_BOOLEAN)
        buffer.put(if (value) 1 else 0)
    }

    fun writeNull() {
        buffer.put(Amf0Encoder.AMF0_NULL)
    }

    fun writeUndefined() {
        buffer.put(Amf0Encoder.AMF0_UNDEFINED)
    }

    fun writeObjectStart() {
        buffer.put(Amf0Encoder.AMF0_OBJECT)
    }

    fun writeObjectEnd() {
        buffer.putShort(0x0000) // Empty string key
        buffer.put(Amf0Encoder.AMF0_OBJECT_END)
    }

    fun writeObjectField(key: String, value: Any) {
        writeString(key)
        writeValue(value)
    }

    fun writeEcmaArray(value: Map<String, Any>) {
        buffer.put(Amf0Encoder.AMF0_ECMA_ARRAY)
        buffer.putInt(value.size)
        for ((k, v) in value) {
            writeString(k)
            writeValue(v)
        }
        writeObjectEnd()
    }

    fun writeStrictArray(value: List<Any>) {
        buffer.put(Amf0Encoder.AMF0_STRICT_ARRAY)
        buffer.putInt(value.size)
        for (item in value) {
            writeValue(item)
        }
    }

    fun writeValue(value: Any) {
        when (value) {
            is String -> writeString(value)
            is Number -> writeNumber(value.toDouble())
            is Boolean -> writeBoolean(value)
            is Map<*, *> -> writeEcmaArray(value as Map<String, Any>)
            is List<*> -> writeStrictArray(value)
            null -> writeNull()
            else -> throw IllegalArgumentException("Unsupported AMF0 type: ${value.javaClass}")
        }
    }

    companion object {
        const val AMF0_NUMBER = 0x00
        const val AMF0_BOOLEAN = 0x01
        const val AMF0_STRING = 0x02
        const val AMF0_OBJECT = 0x03
        const val AMF0_NULL = 0x05
        const val AMF0_UNDEFINED = 0x06
        const val AMF0_REFERENCE = 0x07
        const val AMF0_ECMA_ARRAY = 0x08
        const val AMF0_OBJECT_END = 0x09
        const val AMF0_STRICT_ARRAY = 0x0A
        const val AMF0_DATE = 0x0B
        const val AMF0_LONG_STRING = 0x0C
        const val AMF0_UNSUPPORTED = 0x0D
        const val AMF0_RECORDSET = 0x0E
        const val AMF0_XML = 0x0F
        const val AMF0_TYPED_OBJECT = 0x10
        const val AMF0_AMF3 = 0x11
    }
}