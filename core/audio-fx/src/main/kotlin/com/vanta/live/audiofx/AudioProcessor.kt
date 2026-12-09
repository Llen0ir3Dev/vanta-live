package com.vanta.live.audiofx

import kotlinx.serialization.Serializable

/**
 * Base interface for real-time audio processors.
 *
 * All implementations must be:
 * - Pure Kotlin (no JNI in the hot path)
 * - Real-time safe: no allocations in [process], no locks, no blocking calls
 * - Thread-safe for parameter updates via `@Volatile` fields
 *
 * The [process] method receives input PCM data and writes to the output buffer.
 * Both arrays have the same length: `sampleCount * channels`.
 * Sample format is 16-bit signed integer (PCM_16BIT), interleaved for stereo.
 */
interface AudioProcessor {

    /**
     * Process one block of audio.
     *
     * @param input  Input PCM samples (interleaved 16-bit, length = frames * channels)
     * @param output Output PCM samples (same length as input). Can be the same array for in-place.
     * @param sampleRate Sample rate in Hz (e.g., 48000)
     * @param channels Number of channels (1 = mono, 2 = stereo)
     */
    fun process(input: ShortArray, output: ShortArray, sampleRate: Int, channels: Int)

    /**
     * Reset internal state (filters, envelopes, delay lines, etc.).
     * Called when the audio stream format changes or on start/stop.
     */
    fun reset()

    /**
     * Configure processor parameters at runtime.
     * Implementations should update `@Volatile` fields for lock-free parameter changes.
     *
     * @param params Key-value parameter map. Keys are processor-specific.
     */
    fun configure(params: Map<String, Any>)

    /**
     * Human-readable name for UI/debugging.
     */
    val name: String

    /**
     * Unique identifier for preset serialization.
     */
    val id: String

    /**
     * Whether this processor supports the given channel count.
     */
    fun supportsChannels(channels: Int): Boolean

    /**
     * Current bypass state.
     */
    var isBypassed: Boolean
}

/**
 * Base class for audio processor parameters to enable type-safe configuration.
 */
@Serializable
data class ProcessorParams(
    val params: Map<String, Any> = emptyMap()
) {
    fun <T> get(key: String, default: T): T = (params[key] as? T) ?: default
    fun getFloat(key: String, default: Float): Float = get(key, default)
    fun getInt(key: String, default: Int): Int = get(key, default)
    fun getBoolean(key: String, default: Boolean): Boolean = get(key, default)
}

/**
 * Marker interface for processors that can be serialized as part of a preset.
 */
interface SerializableProcessor : AudioProcessor {
    fun toParams(): ProcessorParams
    companion object {
        fun <T : SerializableProcessor> fromParams(params: ProcessorParams): T
    }
}