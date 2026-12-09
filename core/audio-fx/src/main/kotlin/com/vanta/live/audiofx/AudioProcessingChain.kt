package com.vanta.live.audiofx

import kotlinx.serialization.Serializable

/**
 * Ordered chain of audio processors with per-processor bypass and global enable.
 *
 * Processors are applied in order (index 0 first). The chain manages a single
 * temporary buffer to avoid allocations during processing.
 *
 * Thread-safe for parameter updates (individual processors use @Volatile).
 * Not thread-safe for structural changes (add/remove/reorder) - do those on the control thread.
 */
class AudioProcessingChain : AudioProcessor, SerializableProcessor {

    override val id = "processing_chain"
    override val name = "Processing Chain"

    @Volatile var isBypassed: Boolean = false
    @Volatile var isEnabled: Boolean = true

    private val processors = mutableListOf<AudioProcessor>()
    private var tempBuffer: ShortArray = ShortArray(0)
    private var sampleRate: Int = 48000
    private var channels: Int = 2

    /**
     * Add a processor to the end of the chain.
     */
    fun addProcessor(processor: AudioProcessor) {
        processors.add(processor)
    }

    /**
     * Insert a processor at a specific index.
     */
    fun addProcessorAt(index: Int, processor: AudioProcessor) {
        processors.add(index, processor)
    }

    /**
     * Remove a processor from the chain.
     */
    fun removeProcessor(processor: AudioProcessor): Boolean {
        return processors.remove(processor)
    }

    /**
     * Remove processor at index.
     */
    fun removeProcessorAt(index: Int): AudioProcessor? {
        return if (index in processors.indices) processors.removeAt(index) else null
    }

    /**
     * Get processor at index.
     */
    fun getProcessor(index: Int): AudioProcessor? {
        return processors.getOrNull(index)
    }

    /**
     * Find processor by ID.
     */
    fun findProcessorById(id: String): AudioProcessor? {
        return processors.find { it.id == id }
    }

    /**
     * Get all processors (read-only).
     */
    val allProcessors: List<AudioProcessor> get() = processors.toList()

    /**
     * Get processor count.
     */
    val size: Int get() = processors.size

    /**
     * Check if chain is empty.
     */
    val isEmpty: Boolean get() = processors.isEmpty()

    /**
     * Reorder processor from one index to another.
     */
    fun moveProcessor(fromIndex: Int, toIndex: Int) {
        if (fromIndex in processors.indices && toIndex in processors.indices) {
            val processor = processors.removeAt(fromIndex)
            processors.add(toIndex, processor)
        }
    }

    /**
     * Set bypass state for a specific processor by index.
     */
    fun setProcessorBypassed(index: Int, bypassed: Boolean) {
        processors.getOrNull(index)?.let { it.isBypassed = bypassed }
    }

    /**
     * Set bypass state for a specific processor by ID.
     */
    fun setProcessorBypassedById(id: String, bypassed: Boolean) {
        findProcessorById(id)?.let { it.isBypassed = bypassed }
    }

    /**
     * Enable/disable the entire chain.
     */
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }

    override fun supportsChannels(channels: Int): Boolean {
        return processors.all { it.supportsChannels(channels) }
    }

    override fun configure(params: Map<String, Any>) {
        isBypassed = params.getBoolean("isBypassed", isBypassed)
        isEnabled = params.getBoolean("isEnabled", isEnabled)

        val processorConfigs = params["processors"] as? List<Map<String, Any>>
        if (processorConfigs != null) {
            for ((index, config) in processorConfigs.withIndex()) {
                processors.getOrNull(index)?.configure(config)
            }
        }
    }

    override fun reset() {
        for (processor in processors) {
            processor.reset()
        }
    }

    override fun process(input: ShortArray, output: ShortArray, sampleRate: Int, channels: Int) {
        if (!isEnabled || isBypassed || processors.isEmpty()) {
            if (input !== output) {
                output.copyFrom(input)
            }
            return
        }

        // Ensure temp buffer is large enough
        val frameCount = input.size / channels
        val requiredSize = frameCount * channels
        if (tempBuffer.size < requiredSize) {
            tempBuffer = ShortArray(requiredSize)
        }

        // Update sample rate/channels for all processors
        if (this.sampleRate != sampleRate || this.channels != channels) {
            this.sampleRate = sampleRate
            this.channels = channels
        }

        var currentInput = input
        var currentOutput = output

        for (i in processors.indices) {
            val processor = processors[i]

            // For the last processor, write directly to output
            // For others, ping-pong between temp buffer and output
            if (i == processors.lastIndex) {
                currentOutput = output
            } else if (i % 2 == 0) {
                currentOutput = tempBuffer
            } else {
                currentOutput = output
            }

            processor.process(currentInput, currentOutput, sampleRate, channels)

            // Next iteration reads from what we just wrote
            currentInput = currentOutput
        }

        // If we ended on temp buffer (even number of processors), copy to output
        if (currentInput !== output && processors.size > 1 && processors.lastIndex % 2 == 0) {
            output.copyFrom(tempBuffer)
        }
    }

    override fun toParams(): ProcessorParams = ProcessorParams(mapOf(
        "isBypassed" to isBypassed,
        "isEnabled" to isEnabled,
        "processors" to processors.map { p ->
            if (p is SerializableProcessor) {
                p.toParams().params
            } else {
                mapOf(
                    "id" to p.id,
                    "name" to p.name,
                    "isBypassed" to p.isBypassed
                )
            }
        }
    ))

    companion object {
        override fun fromParams(params: ProcessorParams): AudioProcessingChain {
            val chain = AudioProcessingChain()
            chain.configure(params.params)
            return chain
        }

        /**
         * Create a standard voice processing chain: Gate -> Compressor -> EQ -> Limiter
         */
        fun createVoiceChain(): AudioProcessingChain {
            return AudioProcessingChain().apply {
                addProcessor(NoiseGatePresets.VOICE)
                addProcessor(CompressorPresets.VOCAL)
                addProcessor(EqualizerPresets.VOICE_CLARITY)
                addProcessor(LimiterPresets.STREAMING)
            }
        }

        /**
         * Create a music streaming chain: EQ -> Compressor -> Limiter
         */
        fun createMusicChain(): AudioProcessingChain {
            return AudioProcessingChain().apply {
                addProcessor(EqualizerPresets.MUSIC)
                addProcessor(CompressorPresets.LIGHT)
                addProcessor(LimiterPresets.STREAMING)
            }
        }

        /**
         * Create a broadcast chain: Gate -> Compressor -> EQ -> Compressor -> Limiter
         */
        fun createBroadcastChain(): AudioProcessingChain {
            return AudioProcessingChain().apply {
                addProcessor(NoiseGatePresets.AGGRESSIVE)
                addProcessor(CompressorPresets.BROADCAST)
                addProcessor(EqualizerPresets.VOICE_CLARITY)
                addProcessor(LimiterPresets.MASTERING)
            }
        }
    }
}