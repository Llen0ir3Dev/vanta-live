package com.vanta.live.streaming

import android.util.Log
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Production-grade FLV muxer for RTMP streaming.
 *
 * Generates FLV tags compliant with the FLV specification (v1.0 / v1.1).
 * Supports H.264/AVC video and AAC audio with proper sequence headers.
 *
 * Features:
 * - FLV header with correct audio/video flags
 * - Video tags: AVC sequence header (AVCDecoderConfigurationRecord) + NALU packets
 * - Audio tags: AAC sequence header (AudioSpecificConfig) + raw AAC frames
 * - Metadata tag (onMetaData) with stream dimensions, framerate, bitrates
 * - Proper timestamp handling (milliseconds, 32-bit rollover support)
 * - Previous tag size for seeking support
 *
 * Thread-safety: Not thread-safe. Call from a single thread/coroutine.
 */
class FlvMuxer(
    private val output: OutputStream,
    private val width: Int = 1280,
    private val height: Int = 720,
    private val videoBitrateKbps: Int = 4000,
    private val audioBitrateKbps: Int = 128,
    private val fps: Int = 30,
    private val audioSampleRate: Int = 48000,
    private val audioChannelCount: Int = 2,
) {

    private val TAG = "FlvMuxer"

    // Reusable buffers (real-time safe: no allocations in hot path)
    private val headerBuffer = ByteBuffer.allocate(4096).order(ByteOrder.BIG_ENDIAN)
    private val tagBuffer = ByteBuffer.allocate(16384).order(ByteOrder.BIG_ENDIAN)

    // State
    private var headerWritten = false
    private var videoConfigWritten = false
    private var audioConfigWritten = false
    private var metadataWritten = false

    private var firstVideoPtsUs = -1L
    private var firstAudioPtsUs = -1L
    private var lastVideoTimestamp = 0
    private var lastAudioTimestamp = 0

    // Timestamp rollover tracking
    private var videoTimestampBase = 0L
    private var audioTimestampBase = 0L
    private var lastVideoPtsUs = -1L
    private var lastAudioPtsUs = -1L

    // Cached AVC/AAC config
    private var cachedAvcConfig: ByteArray? = null
    private var cachedAacConfig: ByteArray? = null

    // Statistics
    private var videoFramesWritten = 0L
    private var audioFramesWritten = 0L
    private var totalVideoBytes = 0L
    private var totalAudioBytes = 0L

    init {
        writeHeader()
    }

    /**
     * Writes the FLV file header.
     * Signature: "FLV" (0x46 0x4C 0x56)
     * Version: 1
     * Type flags: Audio (bit 2) | Video (bit 0) = 0x05
     * Data offset: 9 (size of header)
     */
    private fun writeHeader() {
        headerBuffer.clear()
        headerBuffer.put(0x46.toByte()) // 'F'
        headerBuffer.put(0x4C.toByte()) // 'L'
        headerBuffer.put(0x56.toByte()) // 'V'
        headerBuffer.put(0x01.toByte()) // Version 1
        headerBuffer.put(0x05.toByte()) // Type flags: audio + video
        headerBuffer.putInt(9) // Data offset (9 bytes header)
        headerBuffer.putInt(0) // Previous tag size (0 for first tag)

        output.write(headerBuffer.array(), 0, headerBuffer.position())
        headerWritten = true
    }

    /**
     * Writes an H.264/AVC video frame.
     *
     * @param data Annex-B NAL units (one or more NALs per frame)
     * @param ptsUs Presentation timestamp in microseconds
     * @param isKeyframe True if this is an IDR frame
     * @param isCodecConfig True if this is an AVC sequence header (SPS/PPS)
     */
    @Throws(IOException::class)
    fun writeVideoTag(data: ByteArray, ptsUs: Long, isKeyframe: Boolean, isCodecConfig: Boolean) {
        if (!headerWritten) writeHeader()

        // Handle timestamp base/rollover
        val timestampMs = computeTimestamp(ptsUs, lastVideoPtsUs, videoTimestampBase)
        lastVideoPtsUs = ptsUs

        if (firstVideoPtsUs == -1L) firstVideoPtsUs = ptsUs
        val relativeTs = timestampMs - (firstVideoPtsUs / 1000)
        val timestamp32 = relativeTs.toInt()
        lastVideoTimestamp = timestamp32

        tagBuffer.clear()

        // Tag type: Video = 9
        tagBuffer.put(0x09.toByte())

        // Data size placeholder (3 bytes)
        val dataSizePos = tagBuffer.position()
        tagBuffer.position(dataSizePos + 3)

        // Timestamp (24 bits) + Timestamp extended (8 bits)
        tagBuffer.put((timestamp32 shr 16 and 0xFF).toByte())
        tagBuffer.put((timestamp32 shr 8 and 0xFF).toByte())
        tagBuffer.put((timestamp32 and 0xFF).toByte())
        tagBuffer.put((timestamp32 shr 24 and 0xFF).toByte())

        // Stream ID (always 0, 3 bytes)
        tagBuffer.putInt(0)
        tagBuffer.position(tagBuffer.position() - 1) // Only 3 bytes for stream ID

        val dataStart = tagBuffer.position()

        // Video frame type + codec ID
        val frameType = if (isKeyframe) 1 else 2 // 1=keyframe, 2=inter frame
        val codecId = 7 // AVC/H.264
        tagBuffer.put(((frameType shl 4) or codecId).toByte())

        // AVCPacketType: 0 = sequence header, 1 = NALU
        tagBuffer.put(if (isCodecConfig) 0 else 1)

        // CompositionTime (24 bits) - 0 for live streaming
        tagBuffer.putShort(0)
        tagBuffer.put(0)

        if (isCodecConfig) {
            // Write AVCDecoderConfigurationRecord
            val avcConfig = buildAvcDecoderConfig(data)
            cachedAvcConfig = avcConfig
            tagBuffer.put(avcConfig)
            videoConfigWritten = true
        } else {
            // Write NAL units with size prefix (AVCC format)
            writeNaluUnits(tagBuffer, data)
        }

        val dataEnd = tagBuffer.position()
        val dataSize = dataEnd - dataStart

        // Fill in data size (3 bytes, big endian)
        tagBuffer.put(dataSizePos, (dataSize shr 16 and 0xFF).toByte())
        tagBuffer.put(dataSizePos + 1, (dataSize shr 8 and 0xFF).toByte())
        tagBuffer.put(dataSizePos + 2, (dataSize and 0xFF).toByte())

        // Previous tag size (4 bytes)
        val tagSize = dataSize + 11 // 11 bytes header
        tagBuffer.putInt(tagSize)

        tagBuffer.flip()
        output.write(tagBuffer.array(), 0, tagBuffer.limit())

        videoFramesWritten++
        totalVideoBytes += tagBuffer.limit().toLong()
    }

    /**
     * Writes an AAC audio frame.
     *
     * @param data AAC frame data (ADTS header + raw AAC for config, or raw AAC for frames)
     * @param ptsUs Presentation timestamp in microseconds
     * @param isCodecConfig True if this is an AAC sequence header (AudioSpecificConfig)
     */
    @Throws(IOException::class)
    fun writeAudioTag(data: ByteArray, ptsUs: Long, isCodecConfig: Boolean) {
        if (!headerWritten) writeHeader()

        // Handle timestamp base/rollover
        val timestampMs = computeTimestamp(ptsUs, lastAudioPtsUs, audioTimestampBase)
        lastAudioPtsUs = ptsUs

        if (firstAudioPtsUs == -1L) firstAudioPtsUs = ptsUs
        val relativeTs = timestampMs - (firstAudioPtsUs / 1000)
        val timestamp32 = relativeTs.toInt()
        lastAudioTimestamp = timestamp32

        tagBuffer.clear()

        // Tag type: Audio = 8
        tagBuffer.put(0x08.toByte())

        // Data size placeholder (3 bytes)
        val dataSizePos = tagBuffer.position()
        tagBuffer.position(dataSizePos + 3)

        // Timestamp (24 bits) + Timestamp extended (8 bits)
        tagBuffer.put((timestamp32 shr 16 and 0xFF).toByte())
        tagBuffer.put((timestamp32 shr 8 and 0xFF).toByte())
        tagBuffer.put((timestamp32 and 0xFF).toByte())
        tagBuffer.put((timestamp32 shr 24 and 0xFF).toByte())

        // Stream ID (always 0, 3 bytes)
        tagBuffer.putInt(0)
        tagBuffer.position(tagBuffer.position() - 1)

        val dataStart = tagBuffer.position()

        // Sound format (4 bits): 10 = AAC
        // Sound rate (2 bits): 3 = 44kHz (AAC always uses this in FLV, actual rate in config)
        // Sound size (1 bit): 1 = 16-bit
        // Sound type (1 bit): 1 = stereo
        val soundFormat = 10 shl 4 // AAC = 10
        val soundRate = 3 shl 2    // 44kHz flag
        val soundSize = 1 shl 1    // 16-bit
        val soundType = if (audioChannelCount == 2) 1 else 0 // stereo/mono
        tagBuffer.put((soundFormat or soundRate or soundSize or soundType).toByte())

        // AACPacketType: 0 = sequence header, 1 = raw
        tagBuffer.put(if (isCodecConfig) 0 else 1)

        if (isCodecConfig) {
            // Write AudioSpecificConfig (from ADTS or explicit)
            val aacConfig = buildAudioSpecificConfig(data)
            cachedAacConfig = aacConfig
            tagBuffer.put(aacConfig)
            audioConfigWritten = true
        } else {
            // Write raw AAC frame data
            tagBuffer.put(data)
        }

        val dataEnd = tagBuffer.position()
        val dataSize = dataEnd - dataStart

        // Fill in data size
        tagBuffer.put(dataSizePos, (dataSize shr 16 and 0xFF).toByte())
        tagBuffer.put(dataSizePos + 1, (dataSize shr 8 and 0xFF).toByte())
        tagBuffer.put(dataSizePos + 2, (dataSize and 0xFF).toByte())

        // Previous tag size
        val tagSize = dataSize + 11
        tagBuffer.putInt(tagSize)

        tagBuffer.flip()
        output.write(tagBuffer.array(), 0, tagBuffer.limit())

        audioFramesWritten++
        totalAudioBytes += tagBuffer.limit().toLong()
    }

    /**
     * Writes the onMetaData tag with stream information.
     * Should be called after video/audio config are written.
     */
    @Throws(IOException::class)
    fun writeMetadata() {
        if (metadataWritten) return
        if (!videoConfigWritten || !audioConfigWritten) {
            Log.w(TAG, "Writing metadata before config - some players may not handle this well")
        }

        tagBuffer.clear()

        // Tag type: Script Data = 18 (AMF0)
        tagBuffer.put(0x12.toByte())

        // Data size placeholder
        val dataSizePos = tagBuffer.position()
        tagBuffer.position(dataSizePos + 3)

        // Timestamp = 0 for metadata
        tagBuffer.put(0).put(0).put(0).put(0)

        // Stream ID = 0
        tagBuffer.putInt(0)
        tagBuffer.position(tagBuffer.position() - 1)

        val dataStart = tagBuffer.position()

        // AMF0 encoding for onMetaData
        val encoder = Amf0Encoder(tagBuffer)
        encoder.writeString("onMetaData")
        encoder.writeEcmaArray(mapOf(
            "width" to width.toDouble(),
            "height" to height.toDouble(),
            "framerate" to fps.toDouble(),
            "videodatarate" to (videoBitrateKbps / 8.0), // kB/s
            "audiodatarate" to (audioBitrateKbps / 8.0), // kB/s
            "videocodecid" to 7.0, // AVC
            "audiocodecid" to 10.0, // AAC
            "audiosamplerate" to audioSampleRate.toDouble(),
            "audiosamplesize" to 16.0,
            "stereo" to (audioChannelCount == 2),
            "duration" to 0.0, // Live stream
            "filesize" to 0.0,
            "hasVideo" to true,
            "hasAudio" to true,
            "hasMetadata" to true,
            "canSeekToEnd" to false,
            "encoder" to "VANTA Live FLV Muxer",
        ))

        val dataEnd = tagBuffer.position()
        val dataSize = dataEnd - dataStart

        // Fill in data size
        tagBuffer.put(dataSizePos, (dataSize shr 16 and 0xFF).toByte())
        tagBuffer.put(dataSizePos + 1, (dataSize shr 8 and 0xFF).toByte())
        tagBuffer.put(dataSizePos + 2, (dataSize and 0xFF).toByte())

        // Previous tag size
        val tagSize = dataSize + 11
        tagBuffer.putInt(tagSize)

        tagBuffer.flip()
        output.write(tagBuffer.array(), 0, tagBuffer.limit())

        metadataWritten = true
    }

    /**
     * Computes a monotonic timestamp in milliseconds handling rollover.
     */
    private fun computeTimestamp(ptsUs: Long, lastPtsUs: Long, timestampBase: Long): Int {
        var base = timestampBase
        if (lastPtsUs >= 0 && ptsUs < lastPtsUs) {
            // Rollover detected (unlikely with 64-bit ptsUs, but handle anyway)
            base += 0x100000000L / 1000 // ~49 days in ms
        }
        return (base + ptsUs / 1000).toInt()
    }

    /**
     * Builds AVCDecoderConfigurationRecord from SPS/PPS NAL units.
     * Expects annex-B format: 00 00 00 01 67 (SPS) ... 00 00 00 01 68 (PPS)
     */
    private fun buildAvcDecoderConfig(annexBData: ByteArray): ByteArray {
        val buffer = ByteBuffer.allocate(1024).order(ByteOrder.BIG_ENDIAN)

        // Configuration version
        buffer.put(0x01.toByte())

        // Parse SPS to get profile, level, etc.
        var pos = 0
        val sps = findNalUnit(annexBData, pos, 0x67) // SPS
        val pps = findNalUnit(annexBData, pos, 0x68) // PPS

        if (sps != null) {
            // AVCProfileIndication (SPS[1])
            buffer.put(sps[1])
            // profile_compatibility (SPS[2])
            buffer.put(sps[2])
            // AVCLevelIndication (SPS[3])
            buffer.put(sps[3])
        } else {
            // Defaults for Baseline@3.1
            buffer.put(0x42.toByte()) // Baseline
            buffer.put(0x00.toByte())
            buffer.put(0x1F.toByte()) // Level 3.1
        }

        // lengthSizeMinusOne = 3 (4-byte NAL length)
        buffer.put(0xFF.toByte()) // 111111 | 11 = 0xFF

        // Number of SPS (5 bits)
        buffer.put(0xE1.toByte()) // 11100 | 1 = 1 SPS

        if (sps != null) {
            buffer.putShort(sps.size.toShort())
            buffer.put(sps)
        }

        // Number of PPS
        buffer.put(if (pps != null) 1 else 0)

        if (pps != null) {
            buffer.putShort(pps.size.toShort())
            buffer.put(pps)
        }

        val result = ByteArray(buffer.position())
        buffer.flip()
        buffer.get(result)
        return result
    }

    /**
     * Finds a NAL unit of the given type in annex-B data.
     */
    private fun findNalUnit(data: ByteArray, startPos: Int, nalType: Int): ByteArray? {
        var pos = startPos
        while (pos < data.size - 4) {
            // Find start code: 00 00 00 01 or 00 00 01
            if ((data[pos].toInt() and 0xFF) == 0 && (data[pos + 1].toInt() and 0xFF) == 0) {
                var nalStart = pos + 2
                if ((data[nalStart].toInt() and 0xFF) == 0) nalStart++ // 00 00 00 01
                else nalStart++ // 00 00 01

                if (nalStart < data.size && (data[nalStart].toInt() and 0x1F) == nalType) {
                    // Found NAL unit of desired type
                    var nalEnd = nalStart + 1
                    while (nalEnd < data.size - 3) {
                        if ((data[nalEnd].toInt() and 0xFF) == 0 && (data[nalEnd + 1].toInt() and 0xFF) == 0 &&
                            ((data[nalEnd + 2].toInt() and 0xFF) == 0 || (data[nalEnd + 2].toInt() and 0xFF) == 1)) {
                            break
                        }
                        nalEnd++
                    }
                    return data.copyOfRange(nalStart, nalEnd)
                }
                pos = nalStart
            } else {
                pos++
            }
        }
        return null
    }

    /**
     * Writes NAL units in AVCC format (size-prefixed).
     */
    private fun writeNaluUnits(buffer: ByteBuffer, annexBData: ByteArray) {
        var pos = 0
        while (pos < annexBData.size - 4) {
            // Find start code
            if ((annexBData[pos].toInt() and 0xFF) == 0 && (annexBData[pos + 1].toInt() and 0xFF) == 0) {
                var nalStart = pos + 2
                if ((annexBData[nalStart].toInt() and 0xFF) == 0) nalStart++ // 00 00 00 01
                else nalStart++ // 00 00 01

                if (nalStart >= annexBData.size) break

                var nalEnd = nalStart + 1
                while (nalEnd < annexBData.size - 3) {
                    if ((annexBData[nalEnd].toInt() and 0xFF) == 0 && (annexBData[nalEnd + 1].toInt() and 0xFF) == 0 &&
                        ((annexBData[nalEnd + 2].toInt() and 0xFF) == 0 || (annexBData[nalEnd + 2].toInt() and 0xFF) == 1)) {
                        break
                    }
                    nalEnd++
                }

                val nalSize = nalEnd - nalStart
                if (nalSize > 0) {
                    // Write NAL size (4 bytes, big endian)
                    buffer.putInt(nalSize)
                    // Write NAL data
                    buffer.put(annexBData, nalStart, nalSize)
                }

                pos = nalEnd
            } else {
                pos++
            }
        }
    }

    /**
     * Builds AudioSpecificConfig from ADTS header or uses defaults.
     * ADTS header: 12 bits sync + 16 bits header
     */
    private fun buildAudioSpecificConfig(adtsData: ByteArray): ByteArray {
        // If data looks like ADTS (starts with 0xFFF), parse it
        if (adtsData.size >= 2 && (adtsData[0].toInt() and 0xFF) == 0xFF && (adtsData[1].toInt() and 0xF0) == 0xF0) {
            return parseAdtsToAsc(adtsData)
        }
        // Otherwise assume it's already ASC or use defaults
        return buildDefaultAsc()
    }

    private fun parseAdtsToAsc(adtsData: ByteArray): ByteArray {
        // ADTS fixed header (7 bytes)
        val b2 = adtsData[2].toInt() and 0xFF
        val b3 = adtsData[3].toInt() and 0xFF
        val profile = (b2 shr 6) - 1 // MPEG-4 Audio Object Type - 1
        val sampleRateIndex = (b2 shr 2) and 0x0F
        val channelConfig = ((b2 and 0x01) shl 2) or (b3 shr 6)

        val buffer = ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN)
        // AudioSpecificConfig: 5 bits object type + 4 bits sample rate index + 4 bits channel config
        val byte1 = (profile shl 3) or (sampleRateIndex shr 1)
        val byte2 = ((sampleRateIndex and 0x01) shl 7) or (channelConfig shl 3)
        buffer.put(byte1.toByte())
        buffer.put(byte2.toByte())
        return buffer.array()
    }

    private fun buildDefaultAsc(): ByteArray {
        // Default: AAC LC (profile=1), 48kHz (index=3), stereo (config=2)
        val buffer = ByteBuffer.allocate(2).order(ByteOrder.BIG_ENDIAN)
        val objectType = 2 // AAC LC
        val sampleRateIndex = when (audioSampleRate) {
            96000 -> 0
            88200 -> 1
            64000 -> 2
            48000 -> 3
            44100 -> 4
            32000 -> 5
            24000 -> 6
            22050 -> 7
            16000 -> 8
            12000 -> 9
            11025 -> 10
            8000 -> 11
            7350 -> 12
            else -> 3 // 48kHz default
        }
        val channelConfig = audioChannelCount

        val byte1 = (objectType shl 3) or (sampleRateIndex shr 1)
        val byte2 = ((sampleRateIndex and 0x01) shl 7) or (channelConfig shl 3)
        buffer.put(byte1.toByte())
        buffer.put(byte2.toByte())
        return buffer.array()
    }

    @Throws(IOException::class)
    fun flush() {
        output.flush()
    }

    @Throws(IOException::class)
    fun close() {
        output.close()
    }

    data class Stats(
        val videoFramesWritten: Long,
        val audioFramesWritten: Long,
        val totalVideoBytes: Long,
        val totalAudioBytes: Long,
        val lastVideoTimestamp: Int,
        val lastAudioTimestamp: Int,
    )

    fun getStats(): Stats {
        return Stats(
            videoFramesWritten = videoFramesWritten,
            audioFramesWritten = audioFramesWritten,
            totalVideoBytes = totalVideoBytes,
            totalAudioBytes = totalAudioBytes,
            lastVideoTimestamp = lastVideoTimestamp,
            lastAudioTimestamp = lastAudioTimestamp,
        )
    }

    // AMF0 encoder for metadata
    private class Amf0Encoder(private val buffer: ByteBuffer) {
        fun writeString(value: String) {
            val bytes = value.toByteArray(charset = java.nio.charset.StandardCharsets.UTF_8)
            if (bytes.size >= 65536) {
                buffer.put(0x0C.toByte()) // LONG_STRING
                buffer.putInt(bytes.size)
            } else {
                buffer.put(0x02.toByte()) // STRING
                buffer.putShort(bytes.size.toShort())
            }
            buffer.put(bytes)
        }

        fun writeNumber(value: Double) {
            buffer.put(0x00.toByte()) // NUMBER
            buffer.putDouble(value)
        }

        fun writeBoolean(value: Boolean) {
            buffer.put(0x01.toByte()) // BOOLEAN
            buffer.put(if (value) 1 else 0)
        }

        fun writeEcmaArray(value: Map<String, Any>) {
            buffer.put(0x08.toByte()) // ECMA_ARRAY
            buffer.putInt(value.size)
            for ((k, v) in value) {
                writeString(k)
                writeValue(v)
            }
            // Object end marker
            buffer.putShort(0x0000)
            buffer.put(0x09.toByte())
        }

        fun writeValue(value: Any) {
            when (value) {
                is String -> writeString(value)
                is Number -> writeNumber(value.toDouble())
                is Boolean -> writeBoolean(value)
                is Map<*, *> -> writeEcmaArray(value as Map<String, Any>)
                else -> throw IllegalArgumentException("Unsupported AMF0 type: ${value.javaClass}")
            }
        }
    }
}