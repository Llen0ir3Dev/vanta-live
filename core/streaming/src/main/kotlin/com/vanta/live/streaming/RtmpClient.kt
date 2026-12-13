package com.vanta.live.streaming

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * RTMP client: TCP/TLS transport, handshake, chunking and AMF0 commands.
 *
 * Design:
 *  - Plain [Socket] streams (not non-blocking channels) so read/write timeouts
 *    and partial reads are handled by the JDK instead of busy-poll loops.
 *  - One reader coroutine per connection assembles chunks through
 *    [RtmpChunkAssembler] and publishes complete messages on a single shared
 *    channel. Calling [receive] more than once returns that same channel; the
 *    old implementation started a second reader and corrupted state.
 *  - Writes are serialised with a mutex; protocol control messages (Set Chunk
 *    Size, Acknowledgement, ping/pong) are sent from the reader as needed.
 *  - [close] is idempotent and may be called from any coroutine.
 */
class RtmpClient(
    private val host: String,
    private val port: Int = RTMP_DEFAULT_PORT,
    private val useSSL: Boolean = false,
    private val scope: CoroutineScope,
    private val connectionTimeoutMs: Int = 10_000,
    private val socketTimeoutMs: Int = 5_000,
) {

    @Volatile
    private var socket: Socket? = null

    @Volatile
    private var input: InputStream? = null

    @Volatile
    private var output: OutputStream? = null

    private val writeMutex = Mutex()
    private val messages = Channel<Result<RtmpMessage>>(128)
    private val connected = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private val readerJob = AtomicReference<Job?>(null)

    private val outboundChunkSize = AtomicInteger(DEFAULT_CHUNK_SIZE)
    private val ackWindowSize = AtomicInteger(DEFAULT_ACK_WINDOW)
    private val lastAckBytes = AtomicLong(0)

    private val clientRandom = ByteArray(HANDSHAKE_SIZE - 8)
    private val random = SecureRandom()
    private val readScratch = ByteArray(32 * 1024)

    private val bytesSent = AtomicLong(0)
    private val bytesReceived = AtomicLong(0)
    private val messagesSent = AtomicLong(0)
    private val messagesReceived = AtomicLong(0)
    private val lastRttMs = AtomicLong(0)

    private val pendingPings = ConcurrentHashMap<Int, Long>()
    private val handshakeComplete = AtomicBoolean(false)

    val isConnected: Boolean get() = connected.get()

    /**
     * Opens the socket and performs the RTMP simple handshake.
     *
     * Returns a failed [Result] on timeout, TLS failure, protocol mismatch or
     * any I/O error. A failed client is closed and cannot be reused.
     */
    suspend fun connect(): Result<Unit> {
        if (connected.get()) return Result.success(Unit)
        if (closed.get()) return Result.failure(IllegalStateException("RTMP client is closed"))

        return try {
            val plain = Socket()
            plain.tcpNoDelay = true
            plain.sendBufferSize = 256 * 1024
            plain.receiveBufferSize = 256 * 1024
            plain.soTimeout = socketTimeoutMs
            plain.connect(InetSocketAddress(host, port), connectionTimeoutMs)
            socket = plain

            if (useSSL) {
                val context = SSLContext.getInstance("TLS")
                context.init(null, null, random)
                val ssl = context.socketFactory.createSocket(plain, host, port, true) as SSLSocket
                ssl.useClientMode = true
                ssl.soTimeout = socketTimeoutMs
                ssl.startHandshake()
                input = BufferedInputStream(ssl.inputStream, 64 * 1024)
                output = BufferedOutputStream(ssl.outputStream, 64 * 1024)
            } else {
                input = BufferedInputStream(plain.getInputStream(), 64 * 1024)
                output = BufferedOutputStream(plain.getOutputStream(), 64 * 1024)
            }

            performHandshake()
            connected.set(true)
            readerJob.set(scope.launch { readerLoop() })
            Result.success(Unit)
        } catch (e: CancellationException) {
            closeTransport()
            throw e
        } catch (e: Exception) {
            closeTransport()
            Result.failure(
                StreamingException(
                    "RTMP connection to $host:$port failed: ${e.message ?: e.javaClass.simpleName}",
                    e,
                    recoverable = e is IOException,
                ),
            )
        }
    }

    /**
     * Sends one RTMP message, splitting it into chunks of the current outbound
     * chunk size. The payload buffer is consumed (advanced to its limit), which
     * matches the previous public behaviour.
     */
    suspend fun sendChunk(
        chunkStreamId: Int,
        timestamp: Int,
        messageType: Byte,
        messageStreamId: Int,
        payload: ByteBuffer,
    ): Result<Unit> {
        val duplicate = payload.duplicate()
        val bytes = ByteArray(duplicate.remaining())
        duplicate.get(bytes)
        payload.position(payload.limit())
        return sendMessage(
            chunkStreamId = chunkStreamId,
            timestamp = timestamp,
            messageType = messageType.toInt() and 0xFF,
            messageStreamId = messageStreamId,
            payload = bytes,
        )
    }

    /** Sends a fully-formed RTMP message. */
    suspend fun sendMessage(
        chunkStreamId: Int,
        timestamp: Int,
        messageType: Int,
        messageStreamId: Int,
        payload: ByteArray,
    ): Result<Unit> {
        if (!connected.get() || closed.get()) {
            return Result.failure(IllegalStateException("RTMP client is not connected"))
        }
        return try {
            val packet = RtmpChunkWriter.serialize(
                chunkStreamId = chunkStreamId,
                timestamp = timestamp,
                messageType = messageType,
                messageStreamId = messageStreamId,
                payload = payload,
                chunkSize = outboundChunkSize.get(),
            )
            writeMutex.withLock {
                val stream = output ?: throw IOException("RTMP output stream is unavailable")
                stream.write(packet)
                stream.flush()
            }
            bytesSent.addAndGet(payload.size.toLong())
            messagesSent.incrementAndGet()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * The single channel of complete RTMP messages. The channel is closed when
     * the connection ends; failures are delivered as `Result.failure`.
     */
    fun receive(): ReceiveChannel<Result<RtmpMessage>> = messages

    /** Sends an AMF0 command on the command chunk stream (message stream 0). */
    suspend fun sendCommand(
        commandName: String,
        transactionId: Double,
        commandObject: Any?,
        arguments: Array<Any?>,
    ): Result<Unit> = sendCommandOn(
        commandName = commandName,
        transactionId = transactionId,
        commandObject = commandObject,
        arguments = arguments,
        messageStreamId = 0,
        chunkStreamId = CS_ID_COMMAND,
    )

    /** Sends an AMF0 command on a specific message/chunk stream (for publish). */
    suspend fun sendCommandOn(
        commandName: String,
        transactionId: Double,
        commandObject: Any?,
        arguments: Array<Any?>,
        messageStreamId: Int,
        chunkStreamId: Int = CS_ID_COMMAND,
    ): Result<Unit> {
        val encoder = Amf0Encoder()
        encoder.writeString(commandName)
        encoder.writeNumber(transactionId)
        encoder.writeValue(commandObject)
        for (argument in arguments) encoder.writeValue(argument)
        return sendMessage(
            chunkStreamId = chunkStreamId,
            timestamp = 0,
            messageType = MSG_TYPE_COMMAND_AMF0,
            messageStreamId = messageStreamId,
            payload = encoder.toByteArray(),
        )
    }

    /** Changes the outbound chunk size and notifies the peer. */
    suspend fun setChunkSize(size: Int): Result<Unit> {
        if (size !in 1..RtmpChunkAssembler.MAX_CHUNK_SIZE) {
            return Result.failure(IllegalArgumentException("Invalid chunk size: $size"))
        }
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
        payload.putInt(size)
        payload.flip()
        val result = sendChunk(
            chunkStreamId = CS_ID_PROTOCOL,
            timestamp = 0,
            messageType = MSG_TYPE_CHUNK_SIZE.toByte(),
            messageStreamId = 0,
            payload = payload,
        )
        if (result.isSuccess) outboundChunkSize.set(size)
        return result
    }

    /** Backwards-compatible overload; the chunk size is connection-global. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun setChunkSize(csid: Int, size: Int): Result<Unit> = setChunkSize(size)

    /** Sends a window acknowledgement size control message. */
    suspend fun setWindowAckSize(size: Int): Result<Unit> {
        if (size < 0) {
            return Result.failure(IllegalArgumentException("Invalid acknowledgement window: $size"))
        }
        ackWindowSize.set(size)
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
        payload.putInt(size)
        payload.flip()
        return sendChunk(
            CS_ID_PROTOCOL,
            0,
            MSG_TYPE_WINDOW_ACK_SIZE.toByte(),
            0,
            payload,
        )
    }

    /** Sends a set-peer-bandwidth control message. */
    suspend fun setPeerBandwidth(size: Int, limitType: Byte = 2): Result<Unit> {
        val payload = ByteBuffer.allocate(5).order(ByteOrder.BIG_ENDIAN)
        payload.putInt(size)
        payload.put(limitType)
        payload.flip()
        return sendChunk(
            CS_ID_PROTOCOL,
            0,
            MSG_TYPE_SET_PEER_BW.toByte(),
            0,
            payload,
        )
    }

    /** Sends an acknowledgement for the number of bytes received. */
    suspend fun acknowledge(seqNum: Int): Result<Unit> {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
        payload.putInt(seqNum)
        payload.flip()
        return sendChunk(
            CS_ID_PROTOCOL,
            0,
            MSG_TYPE_ACK.toByte(),
            0,
            payload,
        )
    }

    /** Sends a user-control message (event type + 4-byte data). */
    suspend fun sendUserControl(eventType: Short, eventData: Int = 0): Result<Unit> {
        val payload = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
        payload.putShort(eventType)
        payload.putInt(eventData)
        payload.flip()
        return sendChunk(
            CS_ID_PROTOCOL,
            0,
            MSG_TYPE_USER_CONTROL.toByte(),
            0,
            payload,
        )
    }

    /** Sends a ping request (user-control event 6). */
    suspend fun ping(): Result<Unit> {
        val id = (System.nanoTime() / 1_000_000L).toInt()
        pendingPings[id] = System.nanoTime()
        return sendUserControl(USER_CONTROL_PING_REQUEST.toShort(), id)
    }

    /** Latest connection statistics. */
    fun getStats(): ClientStats = ClientStats(
        bytesSent = bytesSent.get(),
        bytesReceived = bytesReceived.get(),
        messagesSent = messagesSent.get(),
        messagesReceived = messagesReceived.get(),
        lastRttMs = lastRttMs.get(),
        isConnected = connected.get(),
    )

    /** Closes the transport. Safe to call multiple times and from any coroutine. */
    suspend fun close() {
        if (!closed.compareAndSet(false, true)) return
        connected.set(false)
        messages.close()
        readerJob.getAndSet(null)?.cancel()
        closeTransport()
    }

    private fun closeTransport() {
        connected.set(false)
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    private fun performHandshake() {
        val out = output ?: throw IOException("RTMP output is unavailable")
        val deadline = System.nanoTime() + connectionTimeoutMs * 1_000_000L

        random.nextBytes(clientRandom)
        val c1 = ByteArray(HANDSHAKE_SIZE)
        val c1Buffer = ByteBuffer.wrap(c1).order(ByteOrder.BIG_ENDIAN)
        c1Buffer.putInt(0) // time
        c1Buffer.putInt(0) // zero field: simple handshake
        c1Buffer.put(clientRandom)

        out.write(RTMP_VERSION)
        out.write(c1)
        out.flush()

        val response = readFully(1 + HANDSHAKE_SIZE * 2, deadline)
        val version = response[0].toInt() and 0xFF
        if (version != RTMP_VERSION) {
            throw IOException("Unsupported RTMP version from server: $version")
        }
        val s1 = response.copyOfRange(1, 1 + HANDSHAKE_SIZE)
        val s2 = response.copyOfRange(1 + HANDSHAKE_SIZE, 1 + HANDSHAKE_SIZE * 2)
        // Simple-handshake servers echo our random in S2[8..]. Complex/digest
        // handshakes derive it instead; both are accepted because the RTMP
        // payload is not encrypted by this handshake. We only require a
        // structurally valid S2.
        if (s2.size != HANDSHAKE_SIZE) {
            throw IOException("Invalid S2 length: ${s2.size}")
        }

        out.write(s1) // C2 echoes S1
        out.flush()
        handshakeComplete.set(true)
    }

    private fun readFully(count: Int, deadlineNanos: Long): ByteArray {
        val stream = input ?: throw IOException("RTMP input is unavailable")
        val result = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val remainingMs = (deadlineNanos - System.nanoTime()) / 1_000_000L
            if (remainingMs <= 0) throw SocketTimeoutException("RTMP handshake timed out")
            try {
                val read = stream.read(result, offset, count - offset)
                if (read < 0) throw EOFException("RTMP server closed the connection during handshake")
                if (read > 0) offset += read
            } catch (timeout: SocketTimeoutException) {
                if (System.nanoTime() >= deadlineNanos) {
                    throw SocketTimeoutException("RTMP handshake timed out")
                }
            }
        }
        return result
    }

    private suspend fun readerLoop() {
        val assembler = RtmpChunkAssembler(DEFAULT_CHUNK_SIZE)
        val channel = messages
        try {
            while (!closed.get() && connected.get()) {
                val read = try {
                    input?.read(readScratch) ?: throw IOException("RTMP input is unavailable")
                } catch (timeout: SocketTimeoutException) {
                    // A quiet connection is normal; keep the reader alive.
                    continue
                }
                if (read < 0) throw EOFException("RTMP server closed the connection")
                if (read == 0) continue
                bytesReceived.addAndGet(read.toLong())

                val frames = assembler.feed(readScratch, 0, read)
                for (frame in frames) {
                    handleControlMessage(assembler, frame)
                    val receivedBytes = bytesReceived.get()
                    val window = ackWindowSize.get()
                    if (window > 0 && receivedBytes - lastAckBytes.get() >= window) {
                        acknowledge(receivedBytes.toInt())
                        lastAckBytes.set(receivedBytes)
                    }
                    messagesReceived.incrementAndGet()
                    channel.send(
                        Result.success(
                            RtmpMessage(
                                chunkStreamId = frame.chunkStreamId,
                                timestamp = frame.timestamp,
                                messageType = frame.messageType.toByte(),
                                messageStreamId = frame.messageStreamId,
                                payload = ByteBuffer.wrap(frame.payload).order(ByteOrder.BIG_ENDIAN),
                            ),
                        ),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (!closed.get()) {
                channel.send(
                    Result.failure(
                        StreamingException(
                            "RTMP read failed: ${t.message ?: t.javaClass.simpleName}",
                            t,
                            recoverable = t is IOException,
                        ),
                    ),
                )
            }
        } finally {
            connected.set(false)
            channel.close()
        }
    }

    private suspend fun handleControlMessage(assembler: RtmpChunkAssembler, frame: RtmpChunkAssembler.Frame) {
        when (frame.messageType) {
            MSG_TYPE_ABORT -> if (frame.payload.size >= 4) {
                assembler.abort(readI32(frame.payload, 0))
            }
            MSG_TYPE_USER_CONTROL -> if (frame.payload.size >= 6) {
                val event = readU16(frame.payload, 0)
                val value = readI32(frame.payload, 2)
                when (event) {
                    USER_CONTROL_PING_REQUEST -> sendUserControl(USER_CONTROL_PING_RESPONSE.toShort(), value)
                    USER_CONTROL_PING_RESPONSE -> {
                        val sentAt = pendingPings.remove(value) ?: return
                        lastRttMs.set(((System.nanoTime() - sentAt) / 1_000_000L).coerceAtLeast(0L))
                    }
                }
            }
        }
    }

    private fun readU16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun readI32(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    data class RtmpMessage(
        val chunkStreamId: Int,
        val timestamp: Int,
        val messageType: Byte,
        val messageStreamId: Int,
        val payload: ByteBuffer,
    ) {
        /** Returns a copy of the message payload without changing the buffer position. */
        fun payloadBytes(): ByteArray {
            val duplicate = payload.duplicate()
            val bytes = ByteArray(duplicate.remaining())
            duplicate.get(bytes)
            return bytes
        }
    }

    data class ClientStats(
        val bytesSent: Long,
        val bytesReceived: Long,
        val messagesSent: Long,
        val messagesReceived: Long,
        val lastRttMs: Long,
        val isConnected: Boolean,
    )

    companion object {
        const val RTMP_DEFAULT_PORT = 1935
        const val RTMPS_DEFAULT_PORT = 443
        const val HANDSHAKE_SIZE = 1536
        const val RTMP_VERSION = 3
        const val DEFAULT_CHUNK_SIZE = 128
        const val DEFAULT_ACK_WINDOW = 2_500_000

        // RTMP message types
        const val MSG_TYPE_CHUNK_SIZE = 1
        const val MSG_TYPE_ABORT = 2
        const val MSG_TYPE_ACK = 3
        const val MSG_TYPE_USER_CONTROL = 4
        const val MSG_TYPE_WINDOW_ACK_SIZE = 5
        const val MSG_TYPE_SET_PEER_BW = 6
        const val MSG_TYPE_AUDIO = 8
        const val MSG_TYPE_VIDEO = 9
        const val MSG_TYPE_DATA_AMF3 = 15
        const val MSG_TYPE_COMMAND_AMF3 = 17
        const val MSG_TYPE_DATA_AMF0 = 18
        const val MSG_TYPE_COMMAND_AMF0 = 20
        const val MSG_TYPE_AGGREGATE = 22

        // Chunk stream IDs
        const val CS_ID_PROTOCOL = 2
        const val CS_ID_COMMAND = 3
        const val CS_ID_AUDIO = 4
        const val CS_ID_DATA = 5
        const val CS_ID_VIDEO = 6

        // User-control event types
        const val USER_CONTROL_PING_REQUEST = 6
        const val USER_CONTROL_PING_RESPONSE = 7

        fun createSSLContext(): SSLContext {
            val context = SSLContext.getInstance("TLS")
            context.init(null, null, SecureRandom())
            return context
        }
    }
}
