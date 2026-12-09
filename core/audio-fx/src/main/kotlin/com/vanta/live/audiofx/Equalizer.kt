package com.vanta.live.audiofx

import kotlinx.serialization.Serializable

/**
 * Real-time parametric equalizer with configurable bands.
 *
 * Supports two modes:
 * - 3-band (Low/Mid/High) shelf/peak filters for quick adjustments
 * - 10-band parametric with full frequency/gain/Q control
 *
 * Each band is a biquad IIR filter (Direct Form I for numerical stability).
 * Stereo-linked: same coefficients applied to both channels, independent state.
 *
 * All parameters `@Volatile` for lock-free updates.
 */
class Equalizer : AudioProcessor, SerializableProcessor {

    override val id = "equalizer"
    override val name = "Equalizer"

    // @Volatile for lock-free parameter updates
    @Volatile var mode: Mode = Mode.PARAMETRIC_10
    @Volatile var bands: Array<Band> = Array(10) { i -> Band.defaultForIndex(i) }
    @Volatile var isBypassed: Boolean = false

    // Internal state
    private var sampleRate: Int = 48000
    private var channels: Int = 2

    // Biquad state per band per channel: [band][channel][state]
    // state[0] = x[n-1], state[1] = x[n-2], state[2] = y[n-1], state[3] = y[n-2]
    private var bandStates: Array<Array<FloatArray>> = Array(0) { Array(0) { FloatArray(4) } }

    // Current coefficients per band: [band][b0, b1, b2, a1, a2]
    private var coefficients: Array<FloatArray> = Array(0) { FloatArray(5) }

    init {
        updateCoefficients()
    }

    enum class Mode {
        THREE_BAND,
        PARAMETRIC_10
    }

    @Serializable
    data class Band(
        val frequency: Float = 1000f,  // Center frequency (Hz)
        val gainDb: Float = 0f,        // Gain in dB (-24 to +24)
        val q: Float = 1f,             // Quality factor (0.1 to 10)
        val type: FilterType = FilterType.PEAK,
        val enabled: Boolean = true
    ) {
        companion object {
            fun defaultForIndex(index: Int): Band = when (index) {
                0 -> Band(32f, 0f, 0.7f, FilterType.LOW_SHELF)
                1 -> Band(64f, 0f, 1f, FilterType.PEAK)
                2 -> Band(125f, 0f, 1f, FilterType.PEAK)
                3 -> Band(250f, 0f, 1f, FilterType.PEAK)
                4 -> Band(500f, 0f, 1f, FilterType.PEAK)
                5 -> Band(1000f, 0f, 1f, FilterType.PEAK)
                6 -> Band(2000f, 0f, 1f, FilterType.PEAK)
                7 -> Band(4000f, 0f, 1f, FilterType.PEAK)
                8 -> Band(8000f, 0f, 1f, FilterType.PEAK)
                9 -> Band(16000f, 0f, 0.7f, FilterType.HIGH_SHELF)
                else -> Band(1000f, 0f, 1f, FilterType.PEAK)
            }

            val THREE_BAND_DEFAULTS = arrayOf(
                Band(100f, 0f, 0.7f, FilterType.LOW_SHELF),
                Band(1000f, 0f, 1f, FilterType.PEAK),
                Band(8000f, 0f, 0.7f, FilterType.HIGH_SHELF)
            )
        }
    }

    enum class FilterType {
        PEAK,
        LOW_SHELF,
        HIGH_SHELF,
        LOW_PASS,
        HIGH_PASS
    }

    override fun supportsChannels(channels: Int): Boolean = channels in 1..2

    override fun configure(params: Map<String, Any>) {
        mode = params.get("mode", mode) as Mode? ?: mode
        isBypassed = params.getBoolean("isBypassed", isBypassed)

        val bandList = params["bands"] as? List<Map<String, Any>>
        if (bandList != null) {
            val newBands = Array(bandList.size) { i ->
                val m = bandList[i]
                Band(
                    frequency = m.getFloat("frequency", 1000f),
                    gainDb = m.getFloat("gainDb", 0f),
                    q = m.getFloat("q", 1f),
                    type = m.get("type", FilterType.PEAK) as FilterType? ?: FilterType.PEAK,
                    enabled = m.getBoolean("enabled", true)
                )
            }
            bands = newBands
        }
        updateCoefficients()
    }

    override fun reset() {
        for (band in bandStates) {
            for (ch in band) {
                ch.fill(0f)
            }
        }
    }

    private fun updateCoefficients() {
        val bandCount = bands.size
        coefficients = Array(bandCount) { FloatArray(5) }
        bandStates = Array(bandCount) { Array(channels) { FloatArray(4) } }

        for (i in 0 until bandCount) {
            val band = bands[i]
            if (!band.enabled || band.gainDb == 0f) {
                coefficients[i] = floatArrayOf(1f, 0f, 0f, 0f, 0f) // Passthrough
                continue
            }
            coefficients[i] = computeBiquadCoefficients(
                band.type,
                band.frequency,
                band.gainDb,
                band.q,
                sampleRate
            )
        }
    }

    /**
     * Compute biquad coefficients for various filter types.
     * Based on Robert Bristow-Johnson's Audio EQ Cookbook.
     * Returns [b0, b1, b2, a1, a2] normalized so a0 = 1.
     */
    private fun computeBiquadCoefficients(
        type: FilterType,
        freq: Float,
        gainDb: Float,
        q: Float,
        sr: Int
    ): FloatArray {
        val w0 = 2f * Math.PI * freq / sr
        val cosW0 = cos(w0).toFloat()
        val sinW0 = sin(w0).toFloat()
        val alpha: Float
        val A = (gainDb / 40f).pow(10f) // sqrt(10^(gain/20))

        return when (type) {
            FilterType.PEAK -> {
                alpha = sinW0 / (2f * q)
                val b0 = 1f + alpha * A
                val b1 = -2f * cosW0
                val b2 = 1f - alpha * A
                val a0 = 1f + alpha / A
                val a1 = -2f * cosW0
                val a2 = 1f - alpha / A
                floatArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
            }
            FilterType.LOW_SHELF -> {
                val s = 1f // Slope = 1
                alpha = sinW0 / 2f * sqrt((A + 1f / A) * (1f / s - 1f) + 2f)
                val b0 = A * ((A + 1f) - (A - 1f) * cosW0 + 2f * sqrt(A) * alpha)
                val b1 = 2f * A * ((A - 1f) - (A + 1f) * cosW0)
                val b2 = A * ((A + 1f) - (A - 1f) * cosW0 - 2f * sqrt(A) * alpha)
                val a0 = (A + 1f) + (A - 1f) * cosW0 + 2f * sqrt(A) * alpha
                val a1 = -2f * ((A - 1f) + (A + 1f) * cosW0)
                val a2 = (A + 1f) + (A - 1f) * cosW0 - 2f * sqrt(A) * alpha
                floatArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
            }
            FilterType.HIGH_SHELF -> {
                val s = 1f
                alpha = sinW0 / 2f * sqrt((A + 1f / A) * (1f / s - 1f) + 2f)
                val b0 = A * ((A + 1f) + (A - 1f) * cosW0 + 2f * sqrt(A) * alpha)
                val b1 = -2f * A * ((A - 1f) + (A + 1f) * cosW0)
                val b2 = A * ((A + 1f) + (A - 1f) * cosW0 - 2f * sqrt(A) * alpha)
                val a0 = (A + 1f) - (A - 1f) * cosW0 + 2f * sqrt(A) * alpha
                val a1 = 2f * ((A - 1f) - (A + 1f) * cosW0)
                val a2 = (A + 1f) - (A - 1f) * cosW0 - 2f * sqrt(A) * alpha
                floatArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
            }
            FilterType.LOW_PASS -> {
                alpha = sinW0 / (2f * q)
                val b0 = (1f - cosW0) / 2f
                val b1 = 1f - cosW0
                val b2 = (1f - cosW0) / 2f
                val a0 = 1f + alpha
                val a1 = -2f * cosW0
                val a2 = 1f - alpha
                floatArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
            }
            FilterType.HIGH_PASS -> {
                alpha = sinW0 / (2f * q)
                val b0 = (1f + cosW0) / 2f
                val b1 = -(1f + cosW0)
                val b2 = (1f + cosW0) / 2f
                val a0 = 1f + alpha
                val a1 = -2f * cosW0
                val a2 = 1f - alpha
                floatArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
            }
        }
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
            // Reallocate state for new channel count
            bandStates = Array(bands.size) { Array(channels) { FloatArray(4) } }
            updateCoefficients()
        }

        val frameCount = input.size / channels
        val inv32768 = 1f / 32768f
        val scale = 32768f

        for (i in 0 until frameCount) {
            val base = i * channels

            for (ch in 0 until channels) {
                var sample = input[base + ch].toInt() * inv32768

                // Process through each band in series
                for (bandIdx in 0 until bands.size) {
                    val coeffs = coefficients[bandIdx]
                    if (coeffs[0] == 1f && coeffs[1] == 0f && coeffs[2] == 0f &&
                        coeffs[3] == 0f && coeffs[4] == 0f) {
                        continue // Passthrough band
                    }

                    val state = bandStates[bandIdx][ch]
                    // Direct Form I: y[n] = b0*x[n] + b1*x[n-1] + b2*x[n-2] - a1*y[n-1] - a2*y[n-2]
                    val xn1 = state[0]
                    val xn2 = state[1]
                    val yn1 = state[2]
                    val yn2 = state[3]

                    val yn = coeffs[0] * sample +
                             coeffs[1] * xn1 +
                             coeffs[2] * xn2 -
                             coeffs[3] * yn1 -
                             coeffs[4] * yn2

                    // Update state
                    state[0] = sample
                    state[1] = xn1
                    state[2] = yn
                    state[3] = yn1

                    sample = yn
                }

                // Clamp and convert back to 16-bit
                val processed = (sample * scale).toInt().coerceIn(Short.MIN_VALUE, Short.MAX_VALUE)
                output[base + ch] = processed.toShort()
            }
        }
    }

    override fun toParams(): ProcessorParams = ProcessorParams(mapOf(
        "mode" to mode,
        "bands" to bands.map { band ->
            mapOf(
                "frequency" to band.frequency,
                "gainDb" to band.gainDb,
                "q" to band.q,
                "type" to band.type,
                "enabled" to band.enabled
            )
        },
        "isBypassed" to isBypassed
    ))

    companion object {
        override fun fromParams(params: ProcessorParams): Equalizer {
            val eq = Equalizer()
            eq.configure(params.params)
            return eq
        }
    }
}

/**
 * Preset configurations for Equalizer.
 */
object EqualizerPresets {
    val FLAT = Equalizer().apply {
        mode = Equalizer.Mode.PARAMETRIC_10
        bands = Array(10) { Equalizer.Band.defaultForIndex(it) }
    }

    val VOICE_CLARITY = Equalizer().apply {
        mode = Equalizer.Mode.PARAMETRIC_10
        bands = arrayOf(
            Equalizer.Band(80f, -3f, 0.7f, Equalizer.FilterType.HIGH_PASS),  // Rumble filter
            Equalizer.Band(120f, -2f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(250f, -1f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(500f, 0f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(1000f, 0f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(2000f, 2f, 1.5f, Equalizer.FilterType.PEAK),  // Presence
            Equalizer.Band(4000f, 3f, 2f, Equalizer.FilterType.PEAK),    // Clarity
            Equalizer.Band(6000f, 2f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(8000f, 1f, 0.7f, Equalizer.FilterType.HIGH_SHELF),
            Equalizer.Band(12000f, 0f, 0.7f, Equalizer.FilterType.HIGH_SHELF)
        )
    }

    val MUSIC = Equalizer().apply {
        mode = Equalizer.Mode.PARAMETRIC_10
        bands = arrayOf(
            Equalizer.Band(32f, 1f, 0.7f, Equalizer.FilterType.LOW_SHELF),
            Equalizer.Band(64f, 1.5f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(125f, 1f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(250f, 0f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(500f, -1f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(1000f, 0f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(2000f, 1f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(4000f, 2f, 1.5f, Equalizer.FilterType.PEAK),
            Equalizer.Band(8000f, 2f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(16000f, 1f, 0.7f, Equalizer.FilterType.HIGH_SHELF)
        )
    }

    val THREE_BAND_VOICE = Equalizer().apply {
        mode = Equalizer.Mode.THREE_BAND
        bands = arrayOf(
            Equalizer.Band(100f, -2f, 0.7f, Equalizer.FilterType.LOW_SHELF),
            Equalizer.Band(1000f, 1f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(8000f, 2f, 0.7f, Equalizer.FilterType.HIGH_SHELF)
        )
    }

    val THREE_BAND_MUSIC = Equalizer().apply {
        mode = Equalizer.Mode.THREE_BAND
        bands = arrayOf(
            Equalizer.Band(100f, 2f, 0.7f, Equalizer.FilterType.LOW_SHELF),
            Equalizer.Band(1000f, 0f, 1f, Equalizer.FilterType.PEAK),
            Equalizer.Band(8000f, 1f, 0.7f, Equalizer.FilterType.HIGH_SHELF)
        )
    }
}