package com.vanta.live.streaming

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.VantaApplication
import com.vanta.live.data.ProjectStore
import com.vanta.live.model.StudioProject
import com.vanta.live.recording.EncoderCapabilities
import com.vanta.live.recording.RecordingPhase
import com.vanta.live.recording.RecordingState
import com.vanta.live.recording.RecordingStatusBus
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * ViewModel for streaming UI state.
 *
 * Holds profiles, active profile, connection health, and stream controls.
 * Integrates with StudioViewModel for unified Studio header.
 */
class StreamViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VantaApplication
    private val container = app.container
    private val projectStore: ProjectStore = container.projectStore

    /** All available platform profiles. */
    val profiles: List<StreamProfile> = StreamProfiles.ALL

    /** Current streaming state from the foreground service. */
    val streamState: StateFlow<StreamState> = StreamStatusBus.state

    /** Current recording state (for dual-output awareness). */
    val recordingState: StateFlow<RecordingState> = RecordingStatusBus.state

    /** Project settings for resolution/fps defaults. */
    val project: StateFlow<StudioProject> = projectStore.project

    /** Encoder-supported presets for this device. */
    val supportedPresets: List<com.vanta.live.model.VideoPreset> = com.vanta.live.model.VideoPreset.values()
        .filter { EncoderCapabilities.isPresetSupported(it.height, it.frameRate) }
        .ifEmpty { listOf(com.vanta.live.model.VideoPreset.P480_30) }

    /** Currently active profile (from settings or default). */
    val activeProfile: StateFlow<StreamProfile> = projectStore.project
        .map { it.settings.streamSettings?.activeProfileId ?: StreamProfiles.DEFAULT.id }
        .distinctUntilChanged()
        .map { StreamProfiles.getById(it) ?: StreamProfiles.DEFAULT }

    /** Current streaming settings (profile + overrides). */
    val streamSettings: StateFlow<StreamSettings> = projectStore.project
        .map { it.settings.streamSettings ?: StreamSettings() }
        .distinctUntilChanged()

    /** Combined UI state for the transport controls. */
    val uiState: StateFlow<StreamUiState> = combine(
        streamState,
        recordingState,
        activeProfile,
        streamSettings,
        project,
    ) { stream, recording, profile, settings, project ->
        StreamUiState(
            streamPhase = stream.phase,
            streamHealth = stream.health,
            streamError = stream.error,
            streamNotice = stream.notice,
            streamElapsedMs = stream.elapsedMs,
            recordingPhase = recording.phase,
            isRecording = recording.isActive,
            activeProfile = profile,
            streamKey = settings.streamKey,
            isConfigured = settings.isValid(),
            canStartStream = stream.phase == StreamPhase.IDLE && settings.isValid() && !recording.isRunningOrBusy,
            canStopStream = stream.isActive,
            isMuted = stream.health?.statusMessage?.contains("muted", ignoreCase = true) == true,
        )
    }.distinctUntilChanged()

    /** Consumes the transient notice from StreamStatusBus. */
    fun consumeStreamNotice() = StreamStatusBus.consumeNotice()

    /** Clears stream error state. */
    fun dismissStreamError() = StreamStatusBus.clearError()

    /** Updates the active streaming profile. */
    fun setActiveProfile(profile: StreamProfile) {
        projectStore.update { project ->
            project.copy(settings = project.settings.copy(
                streamSettings = project.settings.streamSettings?.withProfile(profile) ?: StreamSettings().withProfile(profile)
            ))
        }
    }

    /** Updates the stream key for the current profile. */
    fun setStreamKey(key: String) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(streamKey = key)))
        }
    }

    /** Updates custom server URL (for custom profiles). */
    fun setCustomServerUrl(url: String) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(customServerUrl = url)))
        }
    }

    /** Updates video bitrate override. */
    fun setVideoBitrate(kbps: Int) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(videoBitrateKbps = kbps)))
        }
    }

    /** Updates resolution override. */
    fun setResolution(width: Int, height: Int) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(width = width, height = height)))
        }
    }

    /** Updates frame rate override. */
    fun setFps(fps: Int) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(fps = fps)))
        }
    }

    /** Updates audio bitrate override. */
    fun setAudioBitrate(kbps: Int) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(audioBitrateKbps = kbps)))
        }
    }

    /** Toggles hardware acceleration. */
    fun setHardwareAcceleration(enabled: Boolean) {
        projectStore.update { project ->
            val current = project.settings.streamSettings ?: StreamSettings()
            project.copy(settings = project.settings.copy(streamSettings = current.copy(hardwareAcceleration = enabled)))
        }
    }

    /** Starts streaming — requests screen capture permission and launches StreamService. */
    fun startStreaming(activity: android.app.Activity, resultCode: Int, data: android.content.Intent) {
        val settings = streamSettings.value.toStreamingConfig()
        val intent = StreamService.buildStartIntent(
            context = getApplication<Application>(),
            resultCode = resultCode,
            data = data,
            config = settings,
        )
        try {
            androidx.core.content.ContextCompat.startForegroundService(getApplication(), intent)
        } catch (e: Exception) {
            StreamStatusBus.notice("Could not start stream: ${e.message ?: "unknown error"}")
        }
    }

    /** Stops the active stream. */
    fun stopStreaming() {
        val context = getApplication<Application>()
        context.startService(StreamService.controlIntent(context, StreamNotification.ACTION_STOP_STREAMING))
    }

    /** Toggles stream mute. */
    fun toggleStreamMute() {
        val context = getApplication<Application>()
        context.startService(StreamService.controlIntent(context, StreamNotification.ACTION_TOGGLE_MUTE_STREAMING))
    }

    /** Opens the Studio tab from notification. */
    fun openStudio() {
        val context = getApplication<Application>()
        context.startService(StreamService.controlIntent(context, StreamNotification.ACTION_OPEN_STUDIO_STREAMING))
    }

    /** Gets the effective streaming config for the current settings. */
    fun getEffectiveConfig(): StreamingConfig = streamSettings.value.toStreamingConfig()

    /** Validates current streaming configuration. */
    fun validateConfig(): Boolean = streamSettings.value.isValid()
}

/**
 * Combined UI state for streaming transport controls.
 */
data class StreamUiState(
    val streamPhase: StreamPhase = StreamPhase.IDLE,
    val streamHealth: StreamHealth? = null,
    val streamError: String? = null,
    val streamNotice: String? = null,
    val streamElapsedMs: Long = 0L,
    val recordingPhase: RecordingPhase = RecordingPhase.IDLE,
    val isRecording: Boolean = false,
    val activeProfile: StreamProfile = StreamProfiles.DEFAULT,
    val streamKey: String = "",
    val isConfigured: Boolean = false,
    val canStartStream: Boolean = false,
    val canStopStream: Boolean = false,
    val isMuted: Boolean = false,
) {
    /** Primary status text for the Go Live button. */
    val primaryText: String
        get() = when (streamPhase) {
            StreamPhase.IDLE -> if (isConfigured) "Go Live" else "Setup Stream"
            StreamPhase.CONNECTING -> "Connecting..."
            StreamPhase.STREAMING -> "Live"
            StreamPhase.RECONNECTING -> "Reconnecting..."
            StreamPhase.ERROR -> "Error"
        }

    /** Secondary status detail. */
    val detailText: String?
        get() = when {
            streamError != null -> streamError
            streamPhase == StreamPhase.STREAMING -> {
                val h = streamHealth
                if (h != null) {
                    "${h.videoBitrateKbps} kbps • ${h.fps} fps • ${h.rttMs}ms RTT"
                } else null
            }
            streamPhase == StreamPhase.RECONNECTING -> "Attempting to reconnect..."
            streamNotice != null -> streamNotice
            else -> if (!isConfigured) "Enter stream key to go live" else null
        }

    /** Button color state. */
    val buttonColor: Int
        get() = when (streamPhase) {
            StreamPhase.IDLE -> if (isConfigured) 0xFF00E5A0 else 0xFF6B5BFF // VantaCyan : VantaPurple
            StreamPhase.CONNECTING, StreamPhase.RECONNECTING -> 0xFF00D4FF // VantaCyan
            StreamPhase.STREAMING -> 0xFFE53935 // Red for live
            StreamPhase.ERROR -> 0xFFE53935
        }

    /** Whether to show pulsing animation. */
    val isPulsing: Boolean
        get() = streamPhase == StreamPhase.STREAMING

    /** Whether the stream is in a transitional state. */
    val isTransitional: Boolean
        get() = streamPhase == StreamPhase.CONNECTING || streamPhase == StreamPhase.RECONNECTING
}