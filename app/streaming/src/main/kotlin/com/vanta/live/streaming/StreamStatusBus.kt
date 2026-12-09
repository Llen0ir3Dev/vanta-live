package com.vanta.live.streaming

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-wide streaming status bus.
 *
 * The foreground service ([StreamService]) owns the lifecycle and writes here;
 * the UI ([StreamViewModel], [StreamTransportControls]) only observes.
 *
 * Mirrors the pattern of [com.vanta.live.recording.RecordingStatusBus].
 */
object StreamStatusBus {

    private val _state = MutableStateFlow(StreamState())
    val state: StateFlow<StreamState> = _state.asStateFlow()

    /** Applies a transformation to the current state. */
    fun update(transform: (StreamState) -> StreamState) {
        _state.update(transform)
    }

    /** Replaces the entire state. */
    fun set(state: StreamState) {
        _state.value = state
    }

    /** Resets to idle state. */
    fun reset() {
        _state.value = StreamState()
    }

    /** Posts a transient notice (shown once as a snackbar). */
    fun notice(message: String) {
        _state.update { it.copy(notice = message) }
    }

    /** Sets a terminal error state. */
    fun error(message: String) {
        _state.update { it.copy(phase = StreamPhase.ERROR, error = message) }
    }

    /** Clears the transient notice after it has been consumed. */
    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    /** Clears error state if present, otherwise no-op. */
    fun clearError() {
        _state.update { if (it.phase == StreamPhase.ERROR) StreamState() else it.copy(error = null) }
    }
}