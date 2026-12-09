package com.vanta.live.audiofx

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Complete audio processing preset including chain configuration and routing.
 * Serializable for saving/loading user presets and project files.
 */
@Serializable
data class AudioFxPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val category: Category = Category.CUSTOM,
    val chain: AudioProcessingChain = AudioProcessingChain(),
    val routing: AudioRouting = AudioRouting.MONITOR,
    val version: Int = 1
) {
    enum class Category {
        STREAMING,
        RECORDING,
        VOICE_ONLY,
        MUSIC,
        BROADCAST,
        CUSTOM
    }
}

/**
 * Audio routing modes for per-source configuration.
 */
enum class AudioRouting {
    /** Audio goes to both monitor (headphones) and stream/recording */
    MONITOR,
    /** Audio only goes to stream/recording, not monitor */
    STREAM_ONLY,
    /** Audio only goes to monitor, not stream/recording */
    RECORD_ONLY,
    /** Audio is completely muted */
    MUTE
}

/**
 * Built-in presets for common use cases.
 */
object AudioFxPresets {
    val STREAMING = AudioFxPreset(
        name = "Streaming",
        description = "Optimized for live streaming with noise suppression and loudness control",
        category = AudioFxPreset.Category.STREAMING,
        chain = AudioProcessingChain.createVoiceChain().apply {
            // Add WebRTC APM at the start for noise suppression/AEC
            addProcessorAt(0, WebRtcApmPresets.STREAMING)
        },
        routing = AudioRouting.MONITOR
    )

    val RECORDING = AudioFxPreset(
        name = "Recording",
        description = "Clean recording with minimal processing, high fidelity",
        category = AudioFxPreset.Category.RECORDING,
        chain = AudioProcessingChain().apply {
            addProcessor(EqualizerPresets.FLAT)
            addProcessor(LimiterPresets.MASTERING)
        },
        routing = AudioRouting.MONITOR
    )

    val VOICE_ONLY = AudioFxPreset(
        name = "Voice Only",
        description = "Aggressive noise suppression and voice optimization for calls/meetings",
        category = AudioFxPreset.Category.VOICE_ONLY,
        chain = AudioProcessingChain().apply {
            addProcessor(WebRtcApmPresets.VOICE_ONLY)
            addProcessor(NoiseGatePresets.AGGRESSIVE)
            addProcessor(CompressorPresets.VOCAL)
            addProcessor(EqualizerPresets.VOICE_CLARITY)
            addProcessor(LimiterPresets.LIVE)
        },
        routing = AudioRouting.MONITOR
    )

    val MUSIC = AudioFxPreset(
        name = "Music",
        description = "Music-optimized chain with minimal processing to preserve dynamics",
        category = AudioFxPreset.Category.MUSIC,
        chain = AudioProcessingChain.createMusicChain(),
        routing = AudioRouting.MONITOR
    )

    val BROADCAST = AudioFxPreset(
        name = "Broadcast",
        description = "Professional broadcast chain with multi-stage compression",
        category = AudioFxPreset.Category.BROADCAST,
        chain = AudioProcessingChain.createBroadcastChain(),
        routing = AudioRouting.MONITOR
    )

    val PODCAST = AudioFxPreset(
        name = "Podcast",
        description = "Spoken word optimized with gentle compression and presence boost",
        category = AudioFxPreset.Category.VOICE_ONLY,
        chain = AudioProcessingChain().apply {
            addProcessor(NoiseGatePresets.GENTLE)
            addProcessor(CompressorPresets.VOCAL)
            addProcessor(EqualizerPresets.VOICE_CLARITY)
            addProcessor(LimiterPresets.STREAMING)
        },
        routing = AudioRouting.MONITOR
    )

    val GAMING = AudioFxPreset(
        name = "Gaming",
        description = "Low-latency gaming voice with noise gate and AEC",
        category = AudioFxPreset.Category.STREAMING,
        chain = AudioProcessingChain().apply {
            addProcessor(WebRtcApmPresets.STREAMING)
            addProcessor(NoiseGatePresets.VOICE)
            addProcessor(CompressorPresets.LIGHT)
            addProcessor(LimiterPresets.LIVE)
        },
        routing = AudioRouting.MONITOR
    )

    /** All built-in presets as a list. */
    val ALL_BUILTIN = listOf(
        STREAMING,
        RECORDING,
        VOICE_ONLY,
        MUSIC,
        BROADCAST,
        PODCAST,
        GAMING
    )

    /** Find preset by name (case-insensitive). */
    fun findByName(name: String): AudioFxPreset? {
        return ALL_BUILTIN.find { it.name.equals(name, ignoreCase = true) }
    }

    /** Find preset by category. */
    fun findByCategory(category: AudioFxPreset.Category): List<AudioFxPreset> {
        return ALL_BUILTIN.filter { it.category == category }
    }
}