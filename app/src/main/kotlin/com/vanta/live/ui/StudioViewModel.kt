package com.vanta.live.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.vanta.live.VantaApplication
import com.vanta.live.capture.RecordingService
import com.vanta.live.data.RecordingEntry
import com.vanta.live.model.AudioSource
import com.vanta.live.model.ProjectEditor
import com.vanta.live.model.RecordingSettings
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceFactory
import com.vanta.live.model.SourceProps
import com.vanta.live.model.SourceType
import com.vanta.live.model.StudioProject
import com.vanta.live.model.VideoPreset
import com.vanta.live.recording.EncoderCapabilities
import com.vanta.live.recording.RecordingState
import com.vanta.live.recording.RecordingStatusBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VantaApplication
    private val container = app.container

    // ------------------------------------------------------------- undo / redo

    /** Maximum number of undo steps kept in memory. */
    private val maxHistorySize = 50

    private val _history = MutableStateFlow<History>(History.empty(maxHistorySize))
    val history: StateFlow<History> = _history.asStateFlow()

    /** True when there is an undoable change. */
    val canUndo: StateFlow<Boolean> = _history.map { it.canUndo }.asStateFlow()

    /** True when there is a redoable change. */
    val canRedo: StateFlow<Boolean> = _history.map { it.canRedo }.asStateFlow()

    data class History(
        val snapshots: List<StudioProject>,
        val position: Int,
        val maxSize: Int,
    ) {
        fun canUndo(): Boolean = position > 0
        fun canRedo(): Boolean = position < snapshots.size - 1

        companion object {
            fun empty(maxSize: Int) = History(
                snapshots = emptyList(),
                position = -1,
                maxSize = maxSize,
            )
        }
    }

    /**
     * Captures a snapshot before an edit so it can be undone. Captures are
     * coalesced: consecutive edits without user interaction between them
     * replace the same top entry.
     */
    private var pendingSnapshot: StudioProject? = null
    private var snapshotting = false

    private fun capture() {
        if (snapshotting) return
        pendingSnapshot = project.value
        snapshotting = true
    }

    private fun commitSnapshot() {
        snapshotting = false
        val snapshot = pendingSnapshot
        pendingSnapshot = null
        if (snapshot == null) return
        _history.update { current ->
            val newSnapshots = current.snapshots.take(current.position + 1) + snapshot
            val trimmed = if (newSnapshots.size > current.maxSize) {
                newSnapshots.drop(newSnapshots.size - current.maxSize)
            } else newSnapshots
            History(
                snapshots = trimmed,
                position = trimmed.size - 1,
                maxSize = current.maxSize,
            )
        }
    }

    /** Undoes the most recent user-scoped edit. */
    fun undo() {
        val current = _history.value
        if (!current.canUndo()) return
        val previous = current.snapshots[current.position - 1]
        applySnapshot(previous)
        _history.update { current.copy(position = current.position - 1) }
    }

    /** Redoes the most recently undone edit. */
    fun redo() {
        val current = _history.value
        if (!current.canRedo()) return
        val next = current.snapshots[current.position + 1]
        applySnapshot(next)
        _history.update { current.copy(position = current.position + 1) }
    }

    private fun applySnapshot(project: StudioProject) {
        container.projectStore.update { project }
    }

    private fun edit(block: (StudioProject) -> StudioProject) {
        capture()
        val next = block(project.value)
        container.projectStore.update { next }
        commitSnapshot()
    }

    val project: StateFlow<StudioProject> = container.projectStore.project
    val recordings: StateFlow<List<RecordingEntry>> = container.recordingsRepository.entries
    val recording: StateFlow<RecordingState> = RecordingStatusBus.state

    /** Profiles this device's encoder actually advertises. */
    val supportedPresets: List<VideoPreset> = VideoPreset.values()
        .filter { EncoderCapabilities.isPresetSupported(it.height, it.frameRate) }
        .ifEmpty { listOf(VideoPreset.P480_30) }

    val encoderReport: String = EncoderCapabilities.platformReport()

    val effectivePreset: VideoPreset
        get() {
            val requested = project.value.settings.preset
            return if (requested in supportedPresets) requested else supportedPresets.first()
        }

    fun settingsForRecording(): RecordingSettings =
        project.value.settings.copy(preset = effectivePreset)

    // ------------------------------------------------------------------ scenes

    fun setActiveScene(sceneId: String) = edit { ProjectEditor.activateScene(it, sceneId) }

    fun createScene(name: String) = edit { ProjectEditor.addScene(it, name) }

    fun renameScene(sceneId: String, name: String) =
        edit { ProjectEditor.renameScene(it, sceneId, name) }

    fun duplicateScene(sceneId: String) = edit { ProjectEditor.duplicateScene(it, sceneId) }

    fun deleteScene(sceneId: String) = edit { ProjectEditor.deleteScene(it, sceneId) }

    fun updateScene(updated: StudioProject) = edit { updated }

    // ----------------------------------------------------------------- sources

    fun addSource(type: SourceType) = edit { project ->
        project.activeScene?.let { ProjectEditor.addSource(project, it.id, type) } ?: project
    }

    fun addImageSource(uri: String, asOverlay: Boolean) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        val type = if (asOverlay) SourceType.OVERLAY else SourceType.IMAGE
        val source = SourceFactory.create(
            type = type,
            name = type.title,
            properties = mapOf(SourceProps.IMAGE_URI to uri),
        )
        ProjectEditor.addSource(project, scene.id, source)
    }

    fun setSourceImage(sourceId: String, uri: String) =
        updateSource(sourceId) { source ->
            source.copy(properties = source.properties + (SourceProps.IMAGE_URI to uri))
        }

    fun updateSource(sourceId: String, update: (SourceConfig) -> SourceConfig) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.updateSource(project, scene.id, sourceId, update)
    }

    fun setSourceVisible(sourceId: String, visible: Boolean) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.setSourceVisible(project, scene.id, sourceId, visible)
    }

    fun setSourceLocked(sourceId: String, locked: Boolean) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.setSourceLocked(project, scene.id, sourceId, locked)
    }

    fun duplicateSource(sourceId: String) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.duplicateSource(project, scene.id, sourceId)
    }

    fun removeSource(sourceId: String) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.removeSource(project, scene.id, sourceId)
    }

    fun moveSourceDisplay(fromDisplay: Int, toDisplay: Int) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.moveSourceDisplay(project, scene.id, fromDisplay, toDisplay)
    }

    /**
     * Applies a drag/pinch gesture from the preview to the selected layer.
     * Coordinates are normalised to the 16:9 stage.
     */
    fun applyPreviewGesture(
        sourceId: String,
        focusX: Float,
        focusY: Float,
        panX: Float,
        panY: Float,
        zoom: Float,
        rotationDeg: Float,
    ) = edit { project ->
        val scene = project.activeScene ?: return@edit project
        ProjectEditor.updateSource(project, scene.id, sourceId) { source ->
            if (source.locked || !source.visible) {
                source
            } else {
                val transform = source.transform
                val newWidth = (transform.width * zoom).coerceIn(0.02f, 3f)
                val newHeight = (transform.height * zoom).coerceIn(0.02f, 3f)
                val ratioX = newWidth / transform.width.coerceAtLeast(0.0001f)
                val ratioY = newHeight / transform.height.coerceAtLeast(0.0001f)
                val fx = focusX.coerceIn(0f, 1f)
                val fy = focusY.coerceIn(0f, 1f)
                source.copy(
                    transform = transform.copy(
                        x = fx - (fx - transform.x) * ratioX + panX,
                        y = fy - (fy - transform.y) * ratioY + panY,
                        width = newWidth,
                        height = newHeight,
                        rotationDeg = transform.rotationDeg + rotationDeg,
                    ).sanitized(),
                )
            }
        }
    }

    fun resetTransform(sourceId: String) = updateSource(sourceId) { source ->
        source.copy(transform = SourceFactory.defaultTransform(source.type))
    }

    /**
     * Resizes a layer from a dragged corner. [dragLeft]/[dragTop] describe which
     * edge the handle belongs to; the opposite edge stays anchored.
     */
    fun resizeSource(
        sourceId: String,
        dragLeft: Boolean,
        dragTop: Boolean,
        dx: Float,
        dy: Float,
    ) = updateSource(sourceId) { source ->
        if (source.locked) return@updateSource source
        val t = source.transform
        var left = t.x
        var top = t.y
        var right = t.x + t.width
        var bottom = t.y + t.height
        if (dragLeft) left += dx else right += dx
        if (dragTop) top += dy else bottom += dy
        val minW = 0.06f
        val minH = 0.06f
        if (right - left < minW) {
            if (dragLeft) left = right - minW else right = left + minW
        }
        if (bottom - top < minH) {
            if (dragTop) top = bottom - minH else bottom = top + minH
        }
        source.copy(
            transform = t.copy(
                x = left,
                y = top,
                width = right - left,
                height = bottom - top,
            ),
        )
    }

    // ---------------------------------------------------------------- settings

    fun updateSettings(settings: RecordingSettings) =
        edit { ProjectEditor.updateSettings(it, settings) }

    fun setPreset(preset: VideoPreset) {
        if (preset !in supportedPresets) {
            RecordingStatusBus.notice("${preset.label} is not supported by this device.")
            return
        }
        updateSettings(project.value.settings.copy(preset = preset))
    }

    fun setAudioSource(audioSource: AudioSource) {
        updateSettings(project.value.settings.copy(audioSource = audioSource))
    }

    fun setMicGain(gain: Float) {
        updateSettings(project.value.settings.copy(micGain = gain.coerceIn(0f, 2f)))
    }

    fun setAudioBitrate(kbps: Int) {
        updateSettings(project.value.settings.copy(audioBitrateKbps = kbps.coerceIn(64, 256)))
    }

    fun setLowPowerMode(enabled: Boolean) {
        updateSettings(project.value.settings.copy(lowPowerMode = enabled))
    }

    fun setKeepScreenOn(enabled: Boolean) {
        updateSettings(project.value.settings.copy(keepScreenOn = enabled))
    }

    // --------------------------------------------------------------- recording

    fun pauseRecording() = sendRecordingControl(RecordingService.ACTION_PAUSE)

    fun resumeRecording() = sendRecordingControl(RecordingService.ACTION_RESUME)

    fun stopRecording() = sendRecordingControl(RecordingService.ACTION_STOP)

    fun toggleRecordingMute() = sendRecordingControl(RecordingService.ACTION_TOGGLE_MUTE)

    private fun sendRecordingControl(action: String) {
        runCatching {
            getApplication<Application>().startService(RecordingService.controlIntent(getApplication(), action))
        }
    }

    fun consumeNotice() = RecordingStatusBus.consumeNotice()

    fun dismissRecordingError() = RecordingStatusBus.clearError()

    fun notifyUser(message: String) = RecordingStatusBus.notice(message)

    // -------------------------------------------------------------- recordings

    fun deleteRecording(entry: RecordingEntry) = container.recordingsRepository.delete(entry)

    fun refreshRecordings() = container.recordingsRepository.refresh()
}
