package com.vanta.live.audiofx

import kotlinx.serialization.Serializable

/**
 * Real-time noise gate with configurable threshold, attack, hold, and release times.
 *
 * Processes audio in-place. Stereo-linked: both channels share the same envelope
 * derived from the maximum of the two channels to preserve stereo image.
 *
 * All parameters are `@Volatile` for lock-free updates from the UI thread.
 */
class NoiseGate : AudioProcessor, SerializableProcessor {

    override val id = "noise_gate"
    override val name = "Noise Gate"

    // @Volatile for lock-free parameter updates from UI thread
    @Volatile var thresholdDb: Float = -40f   // Gate opens above this level
    @Volatile var attackMs: Float = 1f        // Time to open fully
    @Volatile var holdMs: Float = 50f         // Time gate stays open after signal drops
    @Volatile var releaseMs: Float = 100f     // Time to close fully
    @Volatile var rangeDb: Float = -80f       // Attenuation when closed (negative = attenuation)
    @Volatile var isBypassed: Boolean = false

    // Internal state
    private var sampleRate: Int = 48000
    private var channels: Int = 1

    // Envelope follower state (stereo-linked)
    private var envelope: Float = 0f
    private var holdTimer: Float = 0f
    private var gateState: GateState = GateState.CLOSED

    // Coefficients (recomputed on parameter change)
    private var attackCoeff: Float = 0f
    private var releaseCoeff: Float = 0f
    private var thresholdLinear: Float = 0f
    private var rangeLinear: Float = 0f

    private enum class GateState { OPEN, CLOSING, CLOSED }

    init {
        updateCoefficients()
    }

    override fun supportsChannels(channels: Int): Boolean = channels in 1..2

    override fun configure(params: Map<String, Any>) {
        thresholdDb = params.getFloat("thresholdDb", thresholdDb)
        attackMs = params.getFloat("attackMs", attackMs)
        holdMs = params.getFloat("holdMs", holdMs)
        releaseMs = params.getFloat("releaseMs", releaseMs)
        rangeDb = params.getFloat("rangeDb", rangeDb)
        isBypassed = params.getBoolean("isBypassed", isBypassed)
        updateCoefficients()
    }

    override fun reset() {
        envelope = 0f
        holdTimer = 0f
        gateState = GateState.CLOSED
    }

    private fun updateCoefficients() {
        // Convert time constants to per-sample coefficients
        // Using exp(-1 / (timeInSeconds * sampleRate))
        val sr = sampleRate.toFloat()
        attackCoeff = if (attackMs > 0f) (-1f / (attackMs * 0.001f * sr)).exp() else 0f
        releaseCoeff = if (releaseMs > 0f) (-1f / (releaseMs * 0.001f * sr)).exp() else 0f

        thresholdLinear = (thresholdDb / 20f).pow(10f)
        rangeLinear = (rangeDb / 20f).pow(10f)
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

        for (i in 0 until frameCount) {
            val base = i * channels

            // Compute peak level across channels (stereo-linked)
            var peak = 0f
            for (ch in 0 until channels) {
                val sample = (input[base + ch].toInt() * inv32768).abs()
                if (sample > peak) peak = sample
            }

            // Envelope follower with attack/release
            if (peak > envelope) {
                envelope = peak + attackCoeff * (envelope - peak)
            } else {
                envelope = peak + releaseCoeff * (envelope - peak)
            }

            // Gate state machine
            when (gateState) {
                GateState.OPEN -> {
                    if (envelope < thresholdLinear) {
                        gateState = GateState.CLOSING
                        holdTimer = holdMs * 0.001f * sampleRate
                    }
                }
                GateState.CLOSING -> {
                    holdTimer -= 1f
                    if (holdTimer <= 0f || envelope >= thresholdLinear) {
                        if (envelope >= thresholdLinear) {
                            gateState = GateState.OPEN
                        } else {
                            gateState = GateState.CLOSED
                        }
                    }
                }
                GateState.CLOSED -> {
                    if (envelope >= thresholdLinear) {
                        gateState = GateState.OPEN
                    }
                }
            }

            // Compute gain
            val gain = when (gateState) {
                GateState.OPEN -> 1f
                GateState.CLOSING -> 1f // Hold phase, full gain
                GateState.CLOSED -> rangeLinear
            }

            // Apply gain to all channels
            for (ch in 0 until channels) {
                val idx = base + ch
                val sample = input[idx].toInt()
                val processed = (sample * gain).toInt().coerceIn(Short.MIN_VALUE, Short.MAX_VALUE)
                output[idx] = processed.toShort()
            }
        }
    }

    override fun toParams(): ProcessorParams = ProcessorParams(mapOf(
        "thresholdDb" to thresholdDb,
        "attackMs" to attackMs,
        "holdMs" to holdMs,
        "releaseMs" to releaseMs,
        "rangeDb" to rangeDb,
        "isBypassed" to isBypassed
    ))

    companion object {
        override fun fromParams(params: ProcessorParams): NoiseGate {
            val gate = NoiseGate()
            gate.configure(params.params)
            return gate
        }
    }
}

/**
 * Preset configurations for NoiseGate.
 */
object NoiseGatePresets {
    val GENTLE = NoiseGate().apply {
        thresholdDb = -40f
        attackMs = 5f
        holdMs = 100f
        releaseMs = 200f
        rangeDb = -20f
    }

    val AGGRESSIVE = NoiseGate().apply {
        thresholdDb = -30f
        attackMs = 0.5f
        holdMs = 10f
        releaseMs = 50f
        rangeDb = -80f
    }

    val VOICE = NoiseGate().apply {
        thresholdDb = -35f
        attackMs = 2f
        holdMs = 50f
        releaseMs = 150f
        rangeDb = -40f
    }
}