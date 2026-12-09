package com.vanta.live.recording

import com.vanta.live.audiofx.AudioProcessor

data class AudioCaptureConfig(
    val enabled: Boolean = true,
    val internalAudio: Boolean = false,
    val bitrateKbps: Int = 128,
    val sampleRate: Int = 48_000,
    val channelCount: Int = 1,
    /** Linear gain applied to captured PCM before encoding. 1.0 is unity. */
    val gain: Float = 1f,
    /** Optional real-time audio processor for effects (noise gate, compressor, EQ, etc.). */
    val audioProcessor: AudioProcessor? = null,
)

data class RecordingConfig(
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val videoBitrateKbps: Int,
    val densityDpi: Int,
    val iFrameIntervalSeconds: Int = 2,
    val lowPowerMode: Boolean = false,
    val audio: AudioCaptureConfig = AudioCaptureConfig(),
)

data class ResolvedRecordingSpec(
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val bitrateKbps: Int,
    val requestedHeight: Int,
) {
    val description: String get() = "${width}x${height} @ ${frameRate}fps"
}
