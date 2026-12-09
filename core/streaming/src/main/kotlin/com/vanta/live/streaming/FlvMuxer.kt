package com.vanta.live.streaming

import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FlvMuxer(private val output: OutputStream) {

    private val buffer = ByteBuffer.allocate(4096).order(ByteOrder.BIG_ENDIAN)
    private var videoTrackWritten = false
    private var audioTrackWritten = false
    private var firstVideoTs = -1L
    private var firstAudioTs = -1L

    init {
        writeHeader()
    }

    private fun writeHeader() {
        buffer.clear()
        // Signature: "FLV"
        buffer.put(0x46.toByte()) // F
        buffer.put(0x4C.toByte()) // L
        buffer.put(0x56.toByte()) // V
        // Version
        buffer.put(0x01.toByte())
        // Type flags: audio (bit 2) | video (bit 0)
        buffer.put(0x05.toByte()) // audio + video
        // Data offset
        buffer.putInt(9)
        // Previous tag size (0)
        buffer.putInt(0)
        output.write(buffer.array(), 0, buffer.position())
    }

    fun writeVideoTag(data: ByteArray, ptsUs: Long, isKeyframe: Boolean, isCodecConfig: Boolean) {
        if (firstVideoTs == -1L) firstVideoTs = ptsUs
        val timestamp = (ptsUs - firstVideoTs) / 1000 // convert to ms
        val timestamp32 = timestamp.toInt()

        buffer.clear()
        // Tag type: Video = 9
        buffer.put(0x09.toByte())
        // Data size (placeholder)
        val dataSizePos = buffer.position()
        buffer.putInt(0)
        // Timestamp (24 bits) + Timestamp extended (8 bits)
        buffer.put((timestamp32 shr 16 and 0xFF).toByte())
        buffer.put((timestamp32 shr 8 and 0xFF).toByte())
        buffer.put((timestamp32 and 0xFF).toByte())
        buffer.put((timestamp32 shr 24 and 0xFF).toByte())
        // Stream ID (always 0)
        buffer.putInt(0)

        val dataStart = buffer.position()

        // Video frame type + codec ID
        val frameType = if (isKeyframe) 1 else 2 // 1=keyframe, 2=inter
        val codecId = 7 // AVC/H.264
        buffer.put(((frameType shl 4) or codecId).toByte())
        // AVCPacketType: 0 = sequence header, 1 = NALU
        buffer.put(if (isCodecConfig) 0 else 1)
        // CompositionTime (24 bits) - 0 for live
        buffer.putShort(0)
        buffer.put(0)

        // Write video data
        buffer.put(data)

        val dataEnd = buffer.position()
        val dataSize = dataEnd - dataStart
        buffer.putInt(dataSizePos, dataSize)

        // Previous tag size
        val tagSize = dataSize + 11 // 11 bytes header
        buffer.putInt(tagSize)

        output.write(buffer.array(), 0, buffer.position())
        videoTrackWritten = true
    }

    fun writeAudioTag(data: ByteArray, ptsUs: Long, isCodecConfig: Boolean) {
        if (firstAudioTs == -1L) firstAudioTs = ptsUs
        val timestamp = (ptsUs - firstAudioTs) / 1000
        val timestamp32 = timestamp.toInt()

        buffer.clear()
        // Tag type: Audio = 8
        buffer.put(0x08.toByte())
        val dataSizePos = buffer.position()
        buffer.putInt(0)
        buffer.put((timestamp32 shr 16 and 0xFF).toByte())
        buffer.put((timestamp32 shr 8 and 0xFF).toByte())
        buffer.put((timestamp32 and 0xFF).toByte())
        buffer.put((timestamp32 shr 24 and 0xFF).toByte())
        buffer.putInt(0)

        val dataStart = buffer.position()

        // Sound format: 10 = AAC
        // Sound rate: 3 = 44kHz (but we use 48kHz, so we'll use 3 and handle in decoder config)
        // Sound size: 1 = 16-bit
        // Sound type: 1 = stereo
        val soundFormat = 10 shl 4 // AAC
        val soundRate = 3 shl 2
        val soundSize = 1 shl 1
        val soundType = 1
        buffer.put((soundFormat or soundRate or soundSize or soundType).toByte())
        // AACPacketType: 0 = sequence header, 1 = raw
        buffer.put(if (isCodecConfig) 0 else 1)

        buffer.put(data)

        val dataEnd = buffer.position()
        val dataSize = dataEnd - dataStart
        buffer.putInt(dataSizePos, dataSize)

        val tagSize = dataSize + 11
        buffer.putInt(tagSize)

        output.write(buffer.array(), 0, buffer.position())
        audioTrackWritten = true
    }

    fun writeMetadata(title: String = "VANTA Live", width: Int = 1280, height: Int = 720) {
        // Optional: write onMetaData tag for players
        // Not implemented for minimal FLV
    }

    @Throws(IOException::class)
    fun flush() {
        output.flush()
    }

    @Throws(IOException::class)
    fun close() {
        output.close()
    }
}