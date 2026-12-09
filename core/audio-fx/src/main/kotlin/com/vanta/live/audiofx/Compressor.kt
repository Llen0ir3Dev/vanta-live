package com.vanta.live.audiofx

import kotlinx.serialization.Serializable

/**
 * Real-time stereo-linked compressor with soft knee, makeup gain, and configurable attack/release.
 *
 * Features:
 * - Stereo-linked processing (single envelope from max of both channels)
 * - Soft knee for smooth transition
 * - RMS-based level detection
 * - Makeup gain compensation
 * - All parameters `@Volatile` for lock-free updates
 */
class Compressor : AudioProcessor, SerializableProcessor {

    override val id = "compressor"
    override val name = "Compressor"

    // @Volatile for lock-free parameter updates
    @Volatile var thresholdDb: Float = -12f     // Compression starts above this
    @Volatile var ratio: Float = 4f             // 1:1 to inf:1 (limiting)
    @Volatile var attackMs: Float = 10f         // Attack time
    @Volatile var releaseMs: Float = 100f       // Release time
    @Volatile var kneeDb: Float = 6f            // Soft knee width in dB
    @Volatile var makeupGainDb: Float = 0f      // Post-compression gain
    @Volatile var isBypassed: Boolean = false

    // Internal state
    private var sampleRate: Int = 48000
    private var channels: Int = 2

    // RMS envelope follower (stereo-linked)
    private var rmsEnvelope: Float = 0f
    private var attackCoeff: Float = 0f
    private var releaseCoeff: Float = 0f

    // Precomputed values
    private var thresholdLinear: Float = 0f
    private var kneeLinear: Float = 0f
    private var makeupGainLinear: Float = 1f

    init {
        updateCoefficients()
    }

    override fun supportsChannels(channels: Int): Boolean = channels in 1..2

    override fun configure(params: Map<String, Any>) {
        thresholdDb = params.getFloat("thresholdDb", thresholdDb)
        ratio = params.getFloat("ratio", ratio).coerceIn(1f, 100f)
        attackMs = params.getFloat("attackMs", attackMs).coerceAtLeast(0.01f)
        releaseMs = params.getFloat("releaseMs", releaseMs).coerceAtLeast(1f)
        kneeDb = params.getFloat("kneeDb", kneeDb).coerceAtLeast(0f)
        makeupGainDb = params.getFloat("makeupGainDb", makeupGainDb)
        isBypassed = params.getBoolean("isBypassed", isBypassed)
        updateCoefficients()
    }

    override fun reset() {
        rmsEnvelope = 0f
    }

    private fun updateCoefficients() {
        val sr = sampleRate.toFloat()
        attackCoeff = (-1f / (attackMs * 0.001f * sr)).exp()
        releaseCoeff = (-1f / (releaseMs * 0.001f * sr)).exp()

        thresholdLinear = (thresholdDb / 20f).pow(10f)
        kneeLinear = (kneeDb / 20f).pow(10f)
        makeupGainLinear = (makeupGainDb / 20f).pow(10f)
    }

    override fun process(input: ShortArray, output: ShortArray, sampleRate: Int, channels: Int) {
        if (isBypassed) {
            if (input !== output) {
                output.copyFrom(input)
            }
            return
        }

        if (this.sampleRate != sampleRate || this.channels != channels) {
            this.sampleRate = sampleRate
            this.channels = channels
            updateCoefficients()
        }

        val frameCount = input.size / channels
        val inv32768 = 1f / 32768f
        val invRatio = 1f / ratio

        for (i in 0 until frameCount) {
            val base = i * channels

            // Compute RMS across channels (stereo-linked)
            var sumSq = 0f
            for (ch in 0 until channels) {
                val sample = input[base + ch].toInt() * inv32768
                sumSq += sample * sample
            }
            val rms = (sumSq / channels).sqrt()

            // RMS envelope follower
            if (rms > rmsEnvelope) {
                rmsEnvelope = rms + attackCoeff * (rmsEnvelope - rms)
            } else {
                rmsEnvelope = rms + releaseCoeff * (rmsEnvelope - rms)
            }

            // Compute gain reduction using soft knee
            // Based on: gain = (x < T - K/2) ? 1 :
            //             (x > T + K/2) ? (x/T)^(1/R - 1) :
            //             (1 + ((x - T + K/2)^2) / (2*K*T*(1 - 1/R)))^(-1)
            val gainDb = when {
                rmsEnvelope <= thresholdLinear / kneeLinear -> 0f
                rmsEnvelope >= thresholdLinear * kneeLinear -> {
                    // Above knee: hard compression
                    20f * (invRatio - 1f) * (rmsEnvelope / thresholdLinear).log10()
                }
                else -> {
                    // Soft knee transition
                    val x = rmsEnvelope / thresholdLinear
                    val k = kneeDb / 20f // knee in linear ratio terms
                    // Simplified soft knee formula
                    val kneeStart = thresholdLinear / kneeLinear
                    val kneeEnd = thresholdLinear * kneeLinear
                    val pos = (rmsEnvelope - kneeStart) / (kneeEnd - kneeStart)
                    val hardGainDb = 20f * (invRatio - 1f) * (rmsEnvelope / thresholdLinear).log10()
                    pos * hardGainDb
                }
            }

            val gainLinear = (gainDb / 20f).pow(10f) * makeupGainLinear

            // Apply gain to all channels
            for (ch in 0 until channels) {
                val idx = base + ch
                val sample = input[idx].toInt()
                val processed = (sample * gainLinear).toInt().coerceIn(Short.MIN_VALUE, Short.MAX_VALUE)
                output[idx] = processed.toShort()
            }
        }
    }

    override fun toParams(): ProcessorParams = ProcessorParams(mapOf(
        "thresholdDb" to thresholdDb,
        "ratio" to ratio,
        "attackMs" to attackMs,
        "releaseMs" to releaseMs,
        "kneeDb" to kneeDb,
        "makeupGainDb" to makeupGainDb,
        "isBypassed" to isBypassed
    ))

    companion object {
        override fun fromParams(params: ProcessorParams): Compressor {
            val comp = Compressor()
            comp.configure(params.params)
            return comp
        }
    }
}

/**
 * Preset configurations for Compressor.
 */
object CompressorPresets {
    val LIGHT = Compressor().apply {
        thresholdDb = -18f
        ratio = 2f
        attackMs = 20f
        releaseMs = 200f
        kneeDb = 6f
        makeupGainDb = 3f
    }

    val VOCAL = Compressor().apply {
        thresholdDb = -12f
        ratio = 3f
        attackMs = 5f
        releaseMs = 100f
        kneeDb = 4f
        makeupGainDb = 4f
    }

    val BROADCAST = Compressor().apply {
        thresholdDb = -6f
        ratio = 6f
        attackMs = 2f
        releaseMs = 50f
        kneeDb = 2f
        makeupGainDb = 6f
    }

    val LIMITER_STYLE = Compressor().apply {
        thresholdDb = -3f
        ratio = 20f
        attackMs = 0.5f
        releaseMs = 20f
        kneeDb = 1f
        makeupGainDb = 0f
    }
}