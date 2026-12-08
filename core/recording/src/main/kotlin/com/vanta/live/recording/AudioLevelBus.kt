package com.vanta.live.recording

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Normalised (0..1) live audio level shared between the recorder and the mixer.
 *
 * The recorder publishes measured PCM levels while recording; the app may run a
 * lightweight microphone monitor while idle. Nothing here is simulated.
 */
object AudioLevelBus {

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    fun publish(value: Float) {
        _level.value = value.coerceIn(0f, 1f)
    }

    fun reset() {
        _level.value = 0f
    }
}
