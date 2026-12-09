package com.vanta.live.audiofx

import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceType
import kotlinx.serialization.Serializable

/**
 * Extension of SourceConfig with per-source audio processing configuration.
 *
 * This allows each audio source in a scene to have its own:
 * - Audio processing chain (EQ, compression, noise gate, etc.)
 * - Routing mode (Monitor, Stream Only, Record Only, Mute)
 * - Volume/pan controls
 *
 * Designed to be stored in SourceConfig.properties for backward compatibility,
 * or as a separate config object in the scene model.
 */
@Serializable
data class PerSourceAudioConfig(
    /** The source this config applies to (by ID) */
    val sourceId: String,

    /** Optional audio processing chain for this source */
    val audioChain: AudioProcessingChain? = null,

    /** Audio routing mode */
    val routing: AudioRouting = AudioRouting.MONITOR,

    /** Source volume (0.0 to 1.0, 1.0 = unity) */
    val volume: Float = 1f,

    /** Pan (-1.0 = left, 0.0 = center, 1.0 = right) */
    val pan: Float = 0f,

    /** Whether this source is muted (overrides routing) */
    val muted: Boolean = false,

    /** Input gain in dB (-60 to +24) applied before processing chain */
    val inputGainDb: Float = 0f,

    /** Output gain in dB (-60 to +24) applied after processing chain */
    val outputGainDb: Float = 0f,

    /** Whether to enable per-source monitoring (hear yourself) */
    val monitorEnabled: Boolean = true,

    /** Monitor volume separate from main volume (0.0 to 1.0) */
    val monitorVolume: Float = 1f,

    /** Audio source type hint for preset selection */
    val sourceTypeHint: SourceTypeHint = SourceTypeHint.AUTO
) {
    /**
     * Create default config for a source.
     */
    companion object {
        fun create(sourceId: String): PerSourceAudioConfig = PerSourceAudioConfig(
            sourceId = sourceId
        )

        fun createWithPreset(sourceId: String, preset: AudioFxPreset): PerSourceAudioConfig = PerSourceAudioConfig(
            sourceId = sourceId,
            audioChain = preset.chain,
            routing = preset.routing
        )
    }
}

/**
 * Hint about the type of audio source for automatic preset selection.
 */
enum class SourceTypeHint {
    AUTO,           // Detect from source properties
    MICROPHONE,     // Live microphone input
    DESKTOP_AUDIO,  // System/internal audio capture
    MUSIC_PLAYBACK, // Music/media playback
    VOICE_CHAT,     // Discord/VoIP input
    GAME_AUDIO,     // Game sound
    VIDEO_FILE,     // Video file playback
    SYNTHESIZER,    // Virtual instrument
    CUSTOM
}

/**
 * Extension functions for SourceConfig to work with PerSourceAudioConfig.
 */
object PerSourceAudioConfigExt {
    private const val PROP_AUDIO_CHAIN = "audioFxChain"
    private const val PROP_ROUTING = "audioFxRouting"
    private const val PROP_VOLUME = "audioFxVolume"
    private const val PROP_PAN = "audioFxPan"
    private const val PROP_MUTED = "audioFxMuted"
    private const val PROP_INPUT_GAIN = "audioFxInputGain"
    private const val PROP_OUTPUT_GAIN = "audioFxOutputGain"
    private const val PROP_MONITOR_ENABLED = "audioFxMonitorEnabled"
    private const val PROP_MONITOR_VOLUME = "audioFxMonitorVolume"
    private const val PROP_SOURCE_TYPE_HINT = "audioFxSourceTypeHint"

    /**
     * Get audio config from source properties (with defaults).
     */
    fun SourceConfig.getAudioConfig(): PerSourceAudioConfig {
        return PerSourceAudioConfig(
            sourceId = id,
            audioChain = null, // Would need deserialization from JSON string
            routing = AudioRouting.valueOf(properties[PROP_ROUTING] ?: AudioRouting.MONITOR.name),
            volume = properties[PROP_VOLUME]?.toFloatOrNull() ?: 1f,
            pan = properties[PROP_PAN]?.toFloatOrNull() ?: 0f,
            muted = properties[PROP_MUTED]?.toBooleanOrNull() ?: false,
            inputGainDb = properties[PROP_INPUT_GAIN]?.toFloatOrNull() ?: 0f,
            outputGainDb = properties[PROP_OUTPUT_GAIN]?.toFloatOrNull() ?: 0f,
            monitorEnabled = properties[PROP_MONITOR_ENABLED]?.toBooleanOrNull() ?: true,
            monitorVolume = properties[PROP_MONITOR_VOLUME]?.toFloatOrNull() ?: 1f,
            sourceTypeHint = SourceTypeHint.valueOf(properties[PROP_SOURCE_TYPE_HINT] ?: SourceTypeHint.AUTO.name)
        )
    }

    /**
     * Apply audio config to source properties.
     */
    fun SourceConfig.setAudioConfig(config: PerSourceAudioConfig): SourceConfig {
        val newProps = properties.toMutableMap().apply {
            put(PROP_ROUTING, config.routing.name)
            put(PROP_VOLUME, config.volume.toString())
            put(PROP_PAN, config.pan.toString())
            put(PROP_MUTED, config.muted.toString())
            put(PROP_INPUT_GAIN, config.inputGainDb.toString())
            put(PROP_OUTPUT_GAIN, config.outputGainDb.toString())
            put(PROP_MONITOR_ENABLED, config.monitorEnabled.toString())
            put(PROP_MONITOR_VOLUME, config.monitorVolume.toString())
            put(PROP_SOURCE_TYPE_HINT, config.sourceTypeHint.name)
            // Note: audioChain serialization would need JSON string storage
        }
        return copy(properties = newProps)
    }

    /**
     * Get the effective volume for monitoring (combines volume, monitorVolume, and mute).
     */
    fun PerSourceAudioConfig.getMonitorGain(): Float {
        return if (muted) 0f else volume * monitorVolume
    }

    /**
     * Get the effective volume for streaming/recording (combines volume and mute).
     */
    fun PerSourceAudioConfig.getStreamGain(): Float {
        return if (muted || routing == AudioRouting.MUTE || routing == AudioRouting.RECORD_ONLY) 0f else volume
    }

    /**
     * Check if this source should be included in the stream/recording mix.
     */
    fun PerSourceAudioConfig.shouldStream(): Boolean {
        return !muted && routing != AudioRouting.MUTE && routing != AudioRouting.MONITOR_ONLY && routing != AudioRouting.RECORD_ONLY
    }

    /**
     * Check if this source should be included in the monitor mix.
     */
    fun PerSourceAudioConfig.shouldMonitor(): Boolean {
        return !muted && monitorEnabled && routing != AudioRouting.MUTE && routing != AudioRouting.STREAM_ONLY
    }
}

/**
 * Mixer configuration for combining multiple audio sources.
 */
@Serializable
data class AudioMixerConfig(
    /** Master output volume (0.0 to 1.0) */
    val masterVolume: Float = 1f,

    /** Master monitor volume (0.0 to 1.0) */
    val masterMonitorVolume: Float = 1f,

    /** Whether to apply limiter on master output */
    val masterLimiterEnabled: Boolean = true,

    /** Master limiter ceiling (dBFS) */
    val masterLimiterCeilingDb: Float = -1f,

    /** Per-source configs */
    val sourceConfigs: Map<String, PerSourceAudioConfig> = emptyMap(),

    /** Global processing chain applied after mixing */
    val masterChain: AudioProcessingChain? = null
) {
    companion object {
        fun createDefault(): AudioMixerConfig = AudioMixerConfig(
            masterChain = AudioProcessingChain().apply {
                addProcessor(LimiterPresets.STREAMING)
            }
        )
    }
}