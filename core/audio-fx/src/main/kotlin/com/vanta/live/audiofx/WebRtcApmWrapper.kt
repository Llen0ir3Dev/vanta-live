package com.vanta.live.audiofx

import kotlinx.serialization.Serializable
import org.webrtc.AudioProcessing

/**
 * Wrapper around WebRTC's AudioProcessingModule (APM) for:
 * - Noise Suppression (NS)
 * - Acoustic Echo Cancellation (AEC)
 * - Automatic Gain Control (AGC)
 * - High-pass filter
 *
 * This runs on the audio thread and processes frames in real-time.
 * WebRTC APM expects 10ms frames at specific sample rates (8/16/32/48 kHz).
 */
class WebRtcApmWrapper : AudioProcessor, SerializableProcessor {

    override val id = "webrtc_apm"
    override val name = "WebRTC Audio Processing"

    // @Volatile for lock-free parameter updates
    @Volatile var noiseSuppressionLevel: NoiseSuppressionLevel = NoiseSuppressionLevel.MODERATE
    @Volatile var echoCancellationEnabled: Boolean = true
    @Volatile var gainControlEnabled: Boolean = true
    @Volatile var gainControlMode: GainControlMode = GainControlMode.ADAPTIVE_ANALOG
    @Volatile var targetLevelDbfs: Int = 3           // Target speech level (-30 to 0 dBFS)
    @Volatile var compressionGainDb: Int = 9         // Max gain for AGC (0-90)
    @Volatile var highPassFilterEnabled: Boolean = true
    @Volatile var isBypassed: Boolean = false

    // Internal state
    private var sampleRate: Int = 48000
    private var channels: Int = 1
    private var apm: AudioProcessing? = null
    private var frameSize: Int = 480 // 10ms at 48kHz
    private var initialized: Boolean = false

    init {
        initialize()
    }

    override fun supportsChannels(channels: Int): Boolean = channels == 1 // WebRTC APM works best with mono

    override fun configure(params: Map<String, Any>) {
        noiseSuppressionLevel = params.get("noiseSuppressionLevel", noiseSuppressionLevel) as NoiseSuppressionLevel? ?: noiseSuppressionLevel
        echoCancellationEnabled = params.getBoolean("echoCancellationEnabled", echoCancellationEnabled)
        gainControlEnabled = params.getBoolean("gainControlEnabled", gainControlEnabled)
        gainControlMode = params.get("gainControlMode", gainControlMode) as GainControlMode? ?: gainControlMode
        targetLevelDbfs = params.getInt("targetLevelDbfs", targetLevelDbfs).coerceIn(-30, 0)
        compressionGainDb = params.getInt("compressionGainDb", compressionGainDb).coerceIn(0, 90)
        highPassFilterEnabled = params.getBoolean("highPassFilterEnabled", highPassFilterEnabled)
        isBypassed = params.getBoolean("isBypassed", isBypassed)

        if (initialized) {
            applySettings()
        }
    }

    override fun reset() {
        apm = null
        initialized = false
        initialize()
    }

    private fun initialize() {
        try {
            val builder = AudioProcessing.Builder()
            apm = builder.create()
            initialized = apm != null
            if (initialized) {
                applySettings()
            }
        } catch (e: Exception) {
            // WebRTC APM initialization failed (e.g., native library not loaded)
            initialized = false
        }
    }

    private fun applySettings() {
        apm?.let {
            // Noise Suppression
            it.noiseSuppression.level = when (noiseSuppressionLevel) {
                NoiseSuppressionLevel.OFF -> AudioProcessing.NoiseSuppression.Level.kOff
                NoiseSuppressionLevel.LOW -> AudioProcessing.NoiseSuppression.Level.kLow
                NoiseSuppressionLevel.MODERATE -> AudioProcessing.NoiseSuppression.Level.kModerate
                NoiseSuppressionLevel.HIGH -> AudioProcessing.NoiseSuppression.Level.kHigh
                NoiseSuppressionLevel.VERY_HIGH -> AudioProcessing.NoiseSuppression.Level.kVeryHigh
            }

            // Echo Cancellation
            it.echoCancellation.isEnabled = echoCancellationEnabled

            // Gain Control
            it.gainControl.isEnabled = gainControlEnabled
            it.gainControl.mode = when (gainControlMode) {
                GainControlMode.ADAPTIVE_ANALOG -> AudioProcessing.GainControl.Mode.kAdaptiveAnalog
                GainControlMode.ADAPTIVE_DIGITAL -> AudioProcessing.GainControl.Mode.kAdaptiveDigital
                GainControlMode.FIXED_DIGITAL -> AudioProcessing.GainControl.Mode.kFixedDigital
            }
            it.gainControl.targetLevelDbfs = targetLevelDbfs
            it.gainControl.compressionGainDb = compressionGainDb

            // High-pass filter
            it.highPassFilter.isEnabled = highPassFilterEnabled
        }
    }

    override fun process(input: ShortArray, output: ShortArray, sampleRate: Int, channels: Int) {
        if (isBypassed || !initialized || apm == null) {
            if (input !== output) {
                output.copyFrom(input)
            }
            return
        }

        // WebRTC APM only supports mono, specific sample rates, and 10ms frames
        if (channels != 1 || sampleRate != this.sampleRate) {
            if (input !== output) {
                output.copyFrom(input)
            }
            return
        }

        // Update sample rate if changed (requires reinit)
        if (this.sampleRate != sampleRate) {
            this.sampleRate = sampleRate
            frameSize = sampleRate / 100 // 10ms
            reset()
            return
        }

        val frameCount = input.size / frameSize
        if (frameCount == 0) {
            if (input !== output) {
                output.copyFrom(input)
            }
            return
        }

        // Process each 10ms frame
        for (i in 0 until frameCount) {
            val offset = i * frameSize
            val frame = input.copyOfRange(offset, offset + frameSize)
            
            val result = apm!!.processStream(frame)
            if (result == AudioProcessing.Error.OK) {
                output.set(offset, frame)
            } else {
                // On error, pass through
                output.set(offset, input.copyOfRange(offset, offset + frameSize))
            }
        }
    }

    override fun toParams(): ProcessorParams = ProcessorParams(mapOf(
        "noiseSuppressionLevel" to noiseSuppressionLevel,
        "echoCancellationEnabled" to echoCancellationEnabled,
        "gainControlEnabled" to gainControlEnabled,
        "gainControlMode" to gainControlMode,
        "targetLevelDbfs" to targetLevelDbfs,
        "compressionGainDb" to compressionGainDb,
        "highPassFilterEnabled" to highPassFilterEnabled,
        "isBypassed" to isBypassed
    ))

    companion object {
        override fun fromParams(params: ProcessorParams): WebRtcApmWrapper {
            val wrapper = WebRtcApmWrapper()
            wrapper.configure(params.params)
            return wrapper
        }
    }
}

/**
 * Noise suppression levels matching WebRTC APM.
 */
enum class NoiseSuppressionLevel {
    OFF,
    LOW,
    MODERATE,
    HIGH,
    VERY_HIGH
}

/**
 * Gain control modes matching WebRTC APM.
 */
enum class GainControlMode {
    ADAPTIVE_ANALOG,
    ADAPTIVE_DIGITAL,
    FIXED_DIGITAL
}

/**
 * Preset configurations for WebRTC APM.
 */
object WebRtcApmPresets {
    val STREAMING = WebRtcApmWrapper().apply {
        noiseSuppressionLevel = NoiseSuppressionLevel.MODERATE
        echoCancellationEnabled = true
        gainControlEnabled = true
        gainControlMode = GainControlMode.ADAPTIVE_ANALOG
        targetLevelDbfs = 3
        compressionGainDb = 9
        highPassFilterEnabled = true
    }

    val CONFERENCE = WebRtcApmWrapper().apply {
        noiseSuppressionLevel = NoiseSuppressionLevel.HIGH
        echoCancellationEnabled = true
        gainControlEnabled = true
        gainControlMode = GainControlMode.ADAPTIVE_DIGITAL
        targetLevelDbfs = 3
        compressionGainDb = 12
        highPassFilterEnabled = true
    }

    val VOICE_ONLY = WebRtcApmWrapper().apply {
        noiseSuppressionLevel = NoiseSuppressionLevel.VERY_HIGH
        echoCancellationEnabled = true
        gainControlEnabled = true
        gainControlMode = GainControlMode.ADAPTIVE_ANALOG
        targetLevelDbfs = 0
        compressionGainDb = 15
        highPassFilterEnabled = true
    }

    val RECORDING = WebRtcApmWrapper().apply {
        noiseSuppressionLevel = NoiseSuppressionLevel.LOW
        echoCancellationEnabled = false // No echo in recording
        gainControlEnabled = false
        highPassFilterEnabled = true
    }

    val MUSIC = WebRtcApmWrapper().apply {
        noiseSuppressionLevel = NoiseSuppressionLevel.OFF // Preserve music quality
        echoCancellationEnabled = false
        gainControlEnabled = false
        highPassFilterEnabled = false
    }
}