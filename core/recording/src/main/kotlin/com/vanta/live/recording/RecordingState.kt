package com.vanta.live.recording

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RecordingPhase {
    IDLE,
    PREPARING,
    RECORDING,
    PAUSED,
    STOPPING,
    ERROR,
}

data class RecordingState(
    val phase: RecordingPhase = RecordingPhase.IDLE,
    val elapsedMs: Long = 0L,
    val fps: Int = 0,
    val bitrateKbps: Int = 0,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Int = 0,
    val muted: Boolean = false,
    val audioEnabled: Boolean = false,
    val outputName: String? = null,
    val savedUri: String? = null,
    /** Transient message shown once as a snackbar. */
    val notice: String? = null,
    val error: String? = null,
) {
    val isBusy: Boolean get() = phase == RecordingPhase.PREPARING || phase == RecordingPhase.STOPPING
    val isActive: Boolean get() = phase == RecordingPhase.RECORDING || phase == RecordingPhase.PAUSED
    val isRunningOrBusy: Boolean get() = isBusy || isActive
}

/**
 * Process-wide recording status. The foreground service owns the lifecycle and
 * writes here; the UI only observes.
 */
object RecordingStatusBus {

    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    fun update(transform: (RecordingState) -> RecordingState) {
        _state.update(transform)
    }

    fun set(state: RecordingState) {
        _state.value = state
    }

    fun reset() {
        _state.value = RecordingState()
    }

    fun notice(message: String) {
        _state.update { it.copy(notice = message) }
    }

    fun error(message: String) {
        _state.update { it.copy(phase = RecordingPhase.ERROR, error = message) }
    }

    fun consumeNotice() {
        _state.update { it.copy(notice = null) }
    }

    fun clearError() {
        _state.update { if (it.phase == RecordingPhase.ERROR) RecordingState() else it.copy(error = null) }
    }
}
