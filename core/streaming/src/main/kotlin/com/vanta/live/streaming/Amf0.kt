package com.vanta.live.streaming

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Date

/**
 * Streaming AMF0 (Action Message Format) encoder.
 *
 * AMF0 is used by RTMP for command messages (`connect`, `publish`, ...) and for
 * the FLV `onMetaData` script tag. This encoder writes directly into an
 * in-memory [ByteArrayOutputStream] so callers never have to size a buffer up
 * front (the old fixed 4 KiB buffer overflowed on large command objects).
 *
 * Thread-safety: not thread-safe. Use one encoder per message.
 */
class Amf0Encoder(
    private val out: ByteArrayOutputStream = ByteArrayOutputStream(128),
) {

    fun writeString(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size >= 0x10000) {
            out.write(TYPE_LONG_STRING)
            writeInt(bytes.size)
        } else {
            out.write(TYPE_STRING)
            writeShort(bytes.size)
        }
        out.write(bytes)
    }

    fun writeNumber(value: Double) {
        out.write(TYPE_NUMBER)
        writeLong(value.toRawBits())
    }

    fun writeBoolean(value: Boolean) {
        out.write(TYPE_BOOLEAN)
        out.write(if (value) 1 else 0)
    }

    fun writeNull() {
        out.write(TYPE_NULL)
    }

    fun writeUndefined() {
        out.write(TYPE_UNDEFINED)
    }

    fun writeObjectStart() {
        out.write(TYPE_OBJECT)
    }

    fun writeObjectEnd() {
        writeShort(0)
        out.write(TYPE_OBJECT_END)
    }

    fun writeObject(value: Map<String, Any?>) {
        out.write(TYPE_OBJECT)
        for ((key, item) in value) {
            writePropertyKey(key)
            writeValue(item)
        }
        writeObjectEnd()
    }

    fun writePropertyKey(key: String) {
        val bytes = key.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size < 0x10000) { "AMF0 property key is too long: ${bytes.size} bytes" }
        writeShort(bytes.size)
        out.write(bytes)
    }

    fun writeEcmaArray(value: Map<String, Any?>) {
        out.write(TYPE_ECMA_ARRAY)
        // The spec allows an approximate/zero count; decoders read until OBJECT_END.
        writeInt(value.size)
        for ((key, item) in value) {
            writePropertyKey(key)
            writeValue(item)
        }
        writeObjectEnd()
    }

    fun writeStrictArray(value: List<Any?>) {
        out.write(TYPE_STRICT_ARRAY)
        writeInt(value.size)
        for (item in value) writeValue(item)
    }

    fun writeDate(millis: Long, timezoneMinutes: Int = 0) {
        out.write(TYPE_DATE)
        writeLong(java.lang.Double.doubleToRawLongBits(millis.toDouble()))
        writeShort(timezoneMinutes and 0xFFFF)
    }

    fun writeValue(value: Any?) {
        when (value) {
            null -> writeNull()
            is String -> writeString(value)
            is Boolean -> writeBoolean(value)
            is Byte, is Short, is Int, is Long, is Float, is Double ->
                writeNumber((value as Number).toDouble())
            is Map<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                writeEcmaArray(value as Map<String, Any?>)
            }
            is List<*> -> writeStrictArray(value)
            is Array<*> -> writeStrictArray(value.toList())
            is Date -> writeDate(value.time)
            else -> throw IllegalArgumentException("Unsupported AMF0 type: ${value.javaClass.name}")
        }
    }

    fun toByteArray(): ByteArray = out.toByteArray()

    fun size(): Int = out.size()

    private fun writeShort(value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeInt(value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun writeLong(value: Long) {
        for (shift in 56 downTo 0 step 8) {
            out.write(((value ushr shift) and 0xFF).toInt())
        }
    }

    companion object {
        const val TYPE_NUMBER = 0x00
        const val TYPE_BOOLEAN = 0x01
        const val TYPE_STRING = 0x02
        const val TYPE_OBJECT = 0x03
        const val TYPE_NULL = 0x05
        const val TYPE_UNDEFINED = 0x06
        const val TYPE_REFERENCE = 0x07
        const val TYPE_ECMA_ARRAY = 0x08
        const val TYPE_OBJECT_END = 0x09
        const val TYPE_STRICT_ARRAY = 0x0A
        const val TYPE_DATE = 0x0B
        const val TYPE_LONG_STRING = 0x0C
        const val TYPE_UNSUPPORTED = 0x0D
        const val TYPE_RECORDSET = 0x0E
        const val TYPE_XML = 0x0F
        const val TYPE_TYPED_OBJECT = 0x10
        const val TYPE_AMF3 = 0x11
    }
}

/**
 * AMF0 decoder used to read RTMP command replies (`_result`, `_error`,
 * `onStatus`) and FLV script data. Values are returned as plain Kotlin types:
 *
 *  - number  -> [Double]
 *  - boolean -> [Boolean]
 *  - string  -> [String]
 *  - object / ECMA array / typed object -> [LinkedHashMap]
 *  - strict array -> [List]
 *  - null / undefined / reference -> `null`
 *  - date -> [Date]
 *
 * AMF3-wrapped values (marker 0x11) are decoded with a deliberately small
 * reader: enough for the flat command objects used by RTMP, not a full AMF3
 * reference-table implementation. If a server sends a construct we do not
 * understand we throw [Amf0Exception] rather than silently corrupting state.
 */
class Amf0Decoder(
    private val data: ByteArray,
    private var position: Int = 0,
) {

    fun hasRemaining(): Boolean = position < data.size

    fun readAll(): List<Any?> {
        val result = ArrayList<Any?>()
        while (hasRemaining()) result.add(readValue())
        return result
    }

    fun readString(): String? {
        if (!hasRemaining()) return null
        val marker = readU8()
        return when (marker) {
            Amf0Encoder.TYPE_STRING -> readUtf8(readU16())
            Amf0Encoder.TYPE_LONG_STRING -> readUtf8(readInt())
            Amf0Encoder.TYPE_NULL, Amf0Encoder.TYPE_UNDEFINED -> null
            else -> {
                position-- // Put back the marker
                null
            }
        }
    }

    fun readNumber(): Double {
        if (!hasRemaining()) return 0.0
        val marker = readU8()
        if (marker != Amf0Encoder.TYPE_NUMBER) {
            position-- // Put back the marker
            return 0.0
        }
        return Double.fromBits(readLong())
    }

    fun readBoolean(): Boolean {
        if (!hasRemaining()) return false
        val marker = readU8()
        if (marker != Amf0Encoder.TYPE_BOOLEAN) {
            position-- // Put back the marker
            return false
        }
        return readU8() != 0
    }

    fun readNull(): Any? {
        if (!hasRemaining()) return null
        val marker = readU8()
        if (marker == Amf0Encoder.TYPE_NULL || marker == Amf0Encoder.TYPE_UNDEFINED) {
            return null
        }
        position-- // Put back the marker
        return null
    }

    fun readObject(): Map<String, Any?>? {
        if (!hasRemaining()) return null
        val marker = readU8()
        if (marker != Amf0Encoder.TYPE_OBJECT && marker != Amf0Encoder.TYPE_ECMA_ARRAY) {
            position-- // Put back the marker
            return null
        }

        if (marker == Amf0Encoder.TYPE_ECMA_ARRAY) {
            readInt() // approximate count; the object-end marker is authoritative
        }

        return readObjectBody()
    }

    fun readValue(): Any? {
        val marker = readU8()
        return when (marker) {
            Amf0Encoder.TYPE_NUMBER -> Double.fromBits(readLong())
            Amf0Encoder.TYPE_BOOLEAN -> readU8() != 0
            Amf0Encoder.TYPE_STRING -> readUtf8(readU16())
            Amf0Encoder.TYPE_LONG_STRING -> readUtf8(readInt())
            Amf0Encoder.TYPE_OBJECT -> readObjectBody()
            Amf0Encoder.TYPE_TYPED_OBJECT -> {
                readUtf8(readU16()) // class name, intentionally discarded
                readObjectBody()
            }
            Amf0Encoder.TYPE_ECMA_ARRAY -> {
                readInt() // approximate count; the object-end marker is authoritative
                readObjectBody()
            }
            Amf0Encoder.TYPE_STRICT_ARRAY -> {
                val count = readInt()
                if (count < 0 || count > MAX_ARRAY_LENGTH) {
                    throw Amf0Exception("Invalid AMF0 array length: $count")
                }
                ArrayList<Any?>(count).apply {
                    repeat(count) { add(readValue()) }
                }
            }
            Amf0Encoder.TYPE_DATE -> {
                val millis = Double.fromBits(readLong()).toLong()
                readU16() // timezone (deprecated)
                Date(millis)
            }
            Amf0Encoder.TYPE_NULL, Amf0Encoder.TYPE_UNDEFINED, Amf0Encoder.TYPE_REFERENCE -> null
            Amf0Encoder.TYPE_XML -> readUtf8(readInt())
            Amf0Encoder.TYPE_AMF3 -> readAmf3Value()
            Amf0Encoder.TYPE_OBJECT_END ->
                throw Amf0Exception("Unexpected AMF0 object-end marker")
            else -> throw Amf0Exception("Unsupported AMF0 marker: 0x${marker.toString(16)}")
        }
    }

    private fun readObjectBody(): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        while (true) {
            if (position + 2 > data.size) throw Amf0Exception("Truncated AMF0 object")
            val keyLength = readU16()
            if (keyLength == 0) {
                if (position >= data.size) throw Amf0Exception("Truncated AMF0 object end")
                val marker = data[position].toInt() and 0xFF
                if (marker == Amf0Encoder.TYPE_OBJECT_END) {
                    position++
                    return result
                }
            }
            val key = readUtf8(keyLength)
            result[key] = readValue()
        }
    }

    /** Minimal AMF3 reader used only for AMF0 marker 0x11 values. */
    private fun readAmf3Value(): Any? {
        val marker = readU8()
        return when (marker) {
            0x00, 0x01 -> null
            0x02 -> false
            0x03 -> true
            0x04 -> readU29().toInt()
            0x05 -> Double.fromBits(readLong())
            0x06 -> readUtf8(readU29())
            0x09 -> {
                val count = readU29()
                if (count > MAX_ARRAY_LENGTH) throw Amf0Exception("AMF3 array too large: $count")
                ArrayList<Any?>(count).apply {
                    repeat(count) { add(readAmf3Value()) }
                }
            }
            0x0A -> {
                val result = LinkedHashMap<String, Any?>()
                while (true) {
                    val key = readUtf8(readU29())
                    if (key.isEmpty()) return result
                    result[key] = readAmf3Value()
                }
            }
            else -> throw Amf0Exception("Unsupported AMF3 marker: 0x${marker.toString(16)}")
        }
    }

    private fun readU8(): Int {
        if (position >= data.size) throw Amf0Exception("Truncated AMF0 data")
        return data[position++].toInt() and 0xFF
    }

    private fun readU16(): Int = (readU8() shl 8) or readU8()

    private fun readInt(): Int = (readU8() shl 24) or (readU8() shl 16) or (readU8() shl 8) or readU8()

    private fun readLong(): Long {
        var value = 0L
        repeat(8) { value = (value shl 8) or readU8().toLong() }
        return value
    }

    private fun readU29(): Int {
        var value = 0
        var byte: Int
        var count = 0
        do {
            if (count == 4) throw Amf0Exception("Invalid AMF3 U29 value")
            byte = readU8()
            if (count < 3) value = (value shl 7) or (byte and 0x7F) else value = (value shl 8) or byte
            count++
        } while (byte and 0x80 != 0)
        return value
    }

    private fun readUtf8(length: Int): String {
        if (length < 0 || position + length > data.size) {
            throw Amf0Exception("Truncated AMF0 string: $length bytes")
        }
        val value = String(data, position, length, StandardCharsets.UTF_8)
        position += length
        return value
    }

    companion object {
        private const val MAX_ARRAY_LENGTH = 1_000_000
    }
}

/** Convenience helpers for the common "encode every argument / decode all" flow. */
object Amf0 {
    fun encode(vararg values: Any?): ByteArray {
        val encoder = Amf0Encoder()
        for (value in values) encoder.writeValue(value)
        return encoder.toByteArray()
    }

    fun decode(bytes: ByteArray): List<Any?> = Amf0Decoder(bytes).readAll()
}

/** Raised when AMF data is malformed or uses an unsupported construct. */
class Amf0Exception(message: String) : Exception(message)
