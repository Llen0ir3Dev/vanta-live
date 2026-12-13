package com.vanta.live.streaming

import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Incremental RTMP chunk-stream assembler.
 *
 * Feed it raw bytes as they arrive from the socket; it returns every complete
 * RTMP message. It is intentionally independent of sockets, Android and
 * coroutines so the trickiest protocol logic can be unit-tested.
 *
 * Correctness notes:
 *  - The chunk size is a *connection-global* property. It starts at 128 and is
 *    changed by a `Set Chunk Size` (type 1) protocol message. The assembler
 *    applies it internally so a chunk that follows the control message in the
 *    same TCP read is parsed with the new size.
 *  - Chunk stream IDs 64..65599 use the 3-byte basic header, whose id field is
 *    little-endian.
 *  - Extended timestamps are honoured for formats 0/1/2 and repeated on format
 *    3 chunks, as required by the RTMP specification.
 */
class RtmpChunkAssembler(initialChunkSize: Int = DEFAULT_CHUNK_SIZE) {

    /** A fully assembled RTMP message. */
    data class Frame(
        val chunkStreamId: Int,
        val timestamp: Int,
        val messageType: Int,
        val messageStreamId: Int,
        val payload: ByteArray,
    )

    /** Current inbound chunk size. */
    var chunkSize: Int = initialChunkSize
        private set

    private var buffer = ByteArray(16 * 1024)
    private var size = 0
    private val streams = HashMap<Int, StreamState>()

    /** Appends [length] bytes and returns all messages that became complete. */
    @Throws(IOException::class)
    fun feed(data: ByteArray, offset: Int = 0, length: Int = data.size): List<Frame> {
        append(data, offset, length)
        val frames = ArrayList<Frame>(4)
        var position = 0
        while (position < size) {
            val result = parseChunk(position) ?: break
            position = result.nextPosition
            val frame = result.frame
            if (frame != null) {
                frames.add(frame)
                applyFlowControl(frame)
            }
        }
        if (position > 0) {
            System.arraycopy(buffer, position, buffer, 0, size - position)
            size -= position
        }
        return frames
    }

    /** Aborts a partially received message (RTMP `Abort Message`, type 2). */
    fun abort(chunkStreamId: Int) {
        streams[chunkStreamId]?.let {
            it.received = 0
            it.accumulator = null
        }
    }

    fun reset() {
        size = 0
        streams.clear()
        chunkSize = DEFAULT_CHUNK_SIZE
    }

    private fun append(data: ByteArray, offset: Int, length: Int) {
        require(offset >= 0 && length >= 0 && offset + length <= data.size) { "Invalid slice" }
        val required = size + length
        if (required > buffer.size) {
            var newSize = buffer.size
            while (newSize < required) newSize *= 2
            buffer = buffer.copyOf(newSize)
        }
        System.arraycopy(data, offset, buffer, size, length)
        size = required
    }

    private fun applyFlowControl(frame: Frame) {
        when (frame.messageType) {
            MSG_TYPE_CHUNK_SIZE -> if (frame.payload.size >= 4) {
                val requested = readI32(frame.payload, 0)
                if (requested in 1..MAX_CHUNK_SIZE) chunkSize = requested
            }
            MSG_TYPE_ABORT -> if (frame.payload.size >= 4) abort(readI32(frame.payload, 0))
        }
    }

    private fun parseChunk(start: Int): ChunkResult? {
        var index = start
        if (index >= size) return null

        val first = buffer[index].toInt() and 0xFF
        index++
        val format = first ushr 6
        var chunkStreamId = first and 0x3F
        when (chunkStreamId) {
            0 -> {
                if (index + 1 > size) return null
                chunkStreamId = 64 + (buffer[index].toInt() and 0xFF)
                index++
            }
            1 -> {
                if (index + 2 > size) return null
                // Little-endian per the RTMP specification.
                chunkStreamId = 64 + ((buffer[index].toInt() and 0xFF) or
                    ((buffer[index + 1].toInt() and 0xFF) shl 8))
                index += 2
            }
        }

        val state = streams.getOrPut(chunkStreamId) { StreamState() }
        var length = state.messageLength
        var messageType = state.messageType
        var messageStreamId = state.messageStreamId
        var delta = state.lastDelta
        var timestamp = state.lastTimestamp
        var extendedField = state.lastExtended
        val newMessage = state.received == 0

        when (format) {
            0 -> {
                if (index + 11 > size) return null
                val timestampField = readU24(buffer, index)
                length = readU24(buffer, index + 3)
                messageType = buffer[index + 6].toInt() and 0xFF
                messageStreamId = readI32LE(buffer, index + 7)
                index += 11
                if (timestampField == EXTENDED_TIMESTAMP_FLAG) {
                    if (index + 4 > size) return null
                    timestamp = readI32(buffer, index)
                    index += 4
                    extendedField = true
                } else {
                    timestamp = timestampField
                    extendedField = false
                }
                delta = 0
            }
            1 -> {
                if (index + 7 > size) return null
                val deltaField = readU24(buffer, index)
                length = readU24(buffer, index + 3)
                messageType = buffer[index + 6].toInt() and 0xFF
                index += 7
                if (deltaField == EXTENDED_TIMESTAMP_FLAG) {
                    if (index + 4 > size) return null
                    delta = readI32(buffer, index)
                    index += 4
                    extendedField = true
                } else {
                    delta = deltaField
                    extendedField = false
                }
                timestamp = state.lastTimestamp + delta
            }
            2 -> {
                if (index + 3 > size) return null
                val deltaField = readU24(buffer, index)
                index += 3
                if (deltaField == EXTENDED_TIMESTAMP_FLAG) {
                    if (index + 4 > size) return null
                    delta = readI32(buffer, index)
                    index += 4
                    extendedField = true
                } else {
                    delta = deltaField
                    extendedField = false
                }
                timestamp = state.lastTimestamp + delta
            }
            3 -> {
                // A format-3 chunk repeats the extended timestamp when the
                // previous message header used one.
                var repeatedExtended: Int? = null
                if (state.lastExtended) {
                    if (index + 4 > size) return null
                    repeatedExtended = readI32(buffer, index)
                    index += 4
                }
                timestamp = if (newMessage) {
                    val effectiveDelta = repeatedExtended ?: state.lastDelta
                    state.lastTimestamp + effectiveDelta
                } else {
                    // Continuation of the message currently being assembled.
                    state.lastTimestamp
                }
                extendedField = state.lastExtended
            }
        }

        if (length < 0 || length > MAX_MESSAGE_SIZE) {
            throw IOException("Invalid RTMP message length: $length")
        }

        val remainingForMessage = length - state.received
        val chunkPayloadSize = minOf(chunkSize, remainingForMessage)
        if (chunkPayloadSize < 0) {
            throw IOException("RTMP message state underflow")
        }
        if (index + chunkPayloadSize > size) return null // need more bytes

        // Commit the header state only once the whole chunk is available.
        state.lastTimestamp = timestamp
        state.lastDelta = if (format == 0) 0 else delta
        state.lastExtended = extendedField
        state.messageLength = length
        state.messageType = messageType
        state.messageStreamId = messageStreamId

        var accumulator = state.accumulator
        if (accumulator == null) {
            accumulator = ByteArray(length)
            state.accumulator = accumulator
        }
        if (chunkPayloadSize > 0) {
            System.arraycopy(buffer, index, accumulator, state.received, chunkPayloadSize)
        }
        state.received += chunkPayloadSize
        index += chunkPayloadSize

        if (state.received >= length) {
            val payload = accumulator
            state.received = 0
            state.accumulator = null
            return ChunkResult(
                nextPosition = index,
                frame = Frame(chunkStreamId, timestamp, messageType, messageStreamId, payload),
            )
        }
        return ChunkResult(nextPosition = index, frame = null)
    }

    private data class ChunkResult(val nextPosition: Int, val frame: Frame?)

    private class StreamState {
        var lastTimestamp = 0
        var lastDelta = 0
        var lastExtended = false
        var messageLength = 0
        var messageType = 0
        var messageStreamId = 0
        var received = 0
        var accumulator: ByteArray? = null
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE = 128
        const val MAX_MESSAGE_SIZE = 16 * 1024 * 1024
        const val MAX_CHUNK_SIZE = 0x7FFFFF
        const val EXTENDED_TIMESTAMP_FLAG = 0xFFFFFF

        const val MSG_TYPE_CHUNK_SIZE = 1
        const val MSG_TYPE_ABORT = 2

        private fun readU24(data: ByteArray, offset: Int): Int =
            ((data[offset].toInt() and 0xFF) shl 16) or
                ((data[offset + 1].toInt() and 0xFF) shl 8) or
                (data[offset + 2].toInt() and 0xFF)

        private fun readI32(data: ByteArray, offset: Int): Int =
            ((data[offset].toInt() and 0xFF) shl 24) or
                ((data[offset + 1].toInt() and 0xFF) shl 16) or
                ((data[offset + 2].toInt() and 0xFF) shl 8) or
                (data[offset + 3].toInt() and 0xFF)

        private fun readI32LE(data: ByteArray, offset: Int): Int =
            (data[offset].toInt() and 0xFF) or
                ((data[offset + 1].toInt() and 0xFF) shl 8) or
                ((data[offset + 2].toInt() and 0xFF) shl 16) or
                ((data[offset + 3].toInt() and 0xFF) shl 24)
    }
}

/**
 * Serialises an RTMP message into chunks. Kept separate from the socket code so
 * the header layout (including extended timestamps and 2/3-byte chunk stream
 * ids) can be unit-tested.
 */
object RtmpChunkWriter {

    @Throws(IOException::class)
    fun serialize(
        chunkStreamId: Int,
        timestamp: Int,
        messageType: Int,
        messageStreamId: Int,
        payload: ByteArray,
        chunkSize: Int,
    ): ByteArray {
        require(chunkStreamId in 2..65599) { "Invalid chunk stream id: $chunkStreamId" }
        require(messageType in 0..255) { "Invalid message type: $messageType" }
        require(chunkSize in 1..RtmpChunkAssembler.MAX_CHUNK_SIZE) { "Invalid chunk size: $chunkSize" }
        if (payload.size > RtmpChunkAssembler.MAX_MESSAGE_SIZE) {
            throw IOException("RTMP message is too large: ${payload.size} bytes")
        }

        val unsignedTimestamp = timestamp.toLong() and 0xFFFFFFFFL
        val extended = unsignedTimestamp >= RtmpChunkAssembler.EXTENDED_TIMESTAMP_FLAG
        val output = ByteArrayOutputStream(payload.size + 32 + (payload.size / chunkSize) * 5)

        var offset = 0
        var first = true
        do {
            val chunkLength = minOf(chunkSize, payload.size - offset)
            writeBasicHeader(output, if (first) 0 else 3, chunkStreamId)
            if (first) {
                writeU24(output, if (extended) RtmpChunkAssembler.EXTENDED_TIMESTAMP_FLAG else timestamp)
                writeU24(output, payload.size)
                output.write(messageType)
                writeI32LE(output, messageStreamId)
                if (extended) writeI32(output, timestamp)
            } else if (extended) {
                writeI32(output, timestamp)
            }
            if (chunkLength > 0) output.write(payload, offset, chunkLength)
            offset += chunkLength
            first = false
        } while (offset < payload.size)

        return output.toByteArray()
    }

    private fun writeBasicHeader(output: ByteArrayOutputStream, format: Int, chunkStreamId: Int) {
        require(chunkStreamId >= 2) { "Chunk stream id must be >= 2" }
        when {
            chunkStreamId < 64 -> output.write((format shl 6) or chunkStreamId)
            chunkStreamId < 320 -> {
                output.write((format shl 6) or 0)
                output.write(chunkStreamId - 64)
            }
            else -> {
                output.write((format shl 6) or 1)
                val value = chunkStreamId - 64
                output.write(value and 0xFF)
                output.write((value ushr 8) and 0xFF)
            }
        }
    }

    private fun writeU24(output: ByteArrayOutputStream, value: Int) {
        output.write((value ushr 16) and 0xFF)
        output.write((value ushr 8) and 0xFF)
        output.write(value and 0xFF)
    }

    private fun writeI32(output: ByteArrayOutputStream, value: Int) {
        output.write((value ushr 24) and 0xFF)
        output.write((value ushr 16) and 0xFF)
        output.write((value ushr 8) and 0xFF)
        output.write(value and 0xFF)
    }

    private fun writeI32LE(output: ByteArrayOutputStream, value: Int) {
        output.write(value and 0xFF)
        output.write((value ushr 8) and 0xFF)
        output.write((value ushr 16) and 0xFF)
        output.write((value ushr 24) and 0xFF)
    }
}
