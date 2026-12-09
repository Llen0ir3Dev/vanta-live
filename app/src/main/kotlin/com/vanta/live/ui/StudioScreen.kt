package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.model.AudioSource
import com.vanta.live.model.Scene
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.StudioProject
import com.vanta.live.model.VideoPreset
import com.vanta.live.recording.AudioLevelBus
import com.vanta.live.recording.RecordingPhase
import com.vanta.live.recording.RecordingState
import com.vanta.live.streaming.StreamPhase
import com.vanta.live.streaming.StreamState
import com.vanta.live.streaming.StreamViewModel
import com.vanta.live.streaming.StreamTransportControls
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    vm: StudioViewModel,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
    onEditScene: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartRecording: () -> Unit,
    onStartStreaming: () -> Unit,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
    val streamState by vm.streamViewModel.streamState.collectAsStateWithLifecycle()
    val audioLevel by AudioLevelBus.level.collectAsStateWithLifecycle()
    val stats = rememberDeviceStats()
    val scene = project.activeScene
    val micActive = !recording.isRunningOrBusy && project.settings.audioSource == AudioSource.MIC
    IdleMicLevelEffect(enabled = micActive)

    var fullscreen by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showNewScene by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<String?>(null) }
    val pickImage = rememberImagePicker { path ->
        vm.addImageSource(path, asOverlay = false)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight && maxWidth > 620.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            StudioHeader(
                recording = recording,
                preset = vm.effectivePreset,
                batteryPercent = stats.batteryPercent,
                batteryCharging = stats.batteryCharging,
                onOpenSettings = onOpenSettings,
            )

            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = screen, vertical = section),
                    horizontalArrangement = Arrangement.spacedBy(section),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.3f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(section),
                    ) {
                        PreviewCard(
                            scene = scene,
                            selectedSourceId = selectedSourceId,
                            recording = recording,
                            preset = vm.effectivePreset,
                            onSelect = onSelectSource,
                            onTransform = vm::applyPreviewGesture,
                            onFullscreen = { fullscreen = true },
                            onEditScene = onEditScene,
                        )
                        TransportCard(
                            recording = recording,
                            project = project,
                            preset = vm.effectivePreset,
                            streamVm = vm.streamViewModel,
                            streamState = streamState,
                            onStartRecording = onStartRecording,
                            onPause = vm::pauseRecording,
                            onResume = vm::resumeRecording,
                            onStop = vm::stopRecording,
                            onToggleMute = vm::toggleRecordingMute,
                            onGoLive = onStartStreaming,
                            onCamera = { infoDialog = "camera" },
                            onOpenSettings = onOpenSettings,
                            onDismissError = vm::dismissRecordingError,
                        )
                        SceneSelector(
                            project = project,
                            onActivate = vm::setActiveScene,
                            onAdd = { showNewScene = true },
                        )
                        Spacer(Modifier.height(xxl))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(section),
                    ) {
                        SourcesPanel(
                            scene = scene,
                            selectedSourceId = selectedSourceId,
                            onSelect = onSelectSource,
                            onToggleVisible = vm::setSourceVisible,
                            onToggleLock = vm::setSourceLocked,
                            onMove = vm::moveSourceDisplay,
                            onAdd = { showAddSheet = true },
                        )
                        AudioMixerCard(
                            project = project,
                            recording = recording,
                            level = audioLevel,
                            onToggleMute = vm::toggleRecordingMute,
                            onGain = vm::setMicGain,
                            onOpenSettings = onOpenSettings,
                        )
                        PerformanceCard(stats = stats, report = vm.encoderReport)
                        Spacer(Modifier.height(xxl))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Background),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = screen,
                        end = screen,
                        top = inline,
                        bottom = huge,
                    ),
                    verticalArrangement = Arrangement.spacedBy(section),
                ) {
                    item {
                        PreviewCard(
                            scene = scene,
                            selectedSourceId = selectedSourceId,
                            recording = recording,
                            preset = vm.effectivePreset,
                            onSelect = onSelectSource,
                            onTransform = vm::applyPreviewGesture,
                            onFullscreen = { fullscreen = true },
                            onEditScene = onEditScene,
                        )
                    }
                    item {
                        TransportCard(
                            recording = recording,
                            project = project,
                            preset = vm.effectivePreset,
                            streamVm = vm.streamViewModel,
                            streamState = streamState,
                            onStartRecording = onStartRecording,
                            onPause = vm::pauseRecording,
                            onResume = vm::resumeRecording,
                            onStop = vm::stopRecording,
                            onToggleMute = vm::toggleRecordingMute,
                            onGoLive = onStartStreaming,
                            onCamera = { infoDialog = "camera" },
                            onOpenSettings = onOpenSettings,
                            onDismissError = vm::dismissRecordingError,
                        )
                    }
                    item {
                        SceneSelector(
                            project = project,
                            onActivate = vm::setActiveScene,
                            onAdd = { showNewScene = true },
                        )
                    }
                    item {
                        SourcesPanel(
                            scene = scene,
                            selectedSourceId = selectedSourceId,
                            onSelect = onSelectSource,
                            onToggleVisible = vm::setSourceVisible,
                            onToggleLock = vm::setSourceLocked,
                            onMove = vm::moveSourceDisplay,
                            onAdd = { showAddSheet = true },
                        )
                    }
                    item {
                        AudioMixerCard(
                            project = project,
                            recording = recording,
                            level = audioLevel,
                            onToggleMute = vm::toggleRecordingMute,
                            onGain = vm::setMicGain,
                            onOpenSettings = onOpenSettings,
                        )
                    }
                    item { PerformanceCard(stats = stats, report = vm.encoderReport) }
                }
            }
        }
    }

    if (fullscreen && scene != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { fullscreen = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                StagePreview(
                    scene = scene,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = inline),
                )
                VantaIconButton(
                    onClick = { fullscreen = false },
                    contentDescription = "Close fullscreen preview",
                    variant = IconButtonVariant.Ghost,
                    tint = TextPrimary,
                    size = IconButtonSize.Medium,
                ) {
                    VantaIcon(Glyph.CLOSE, Modifier.size(20.dp), TextPrimary)
                }
            }
        }
    }

    if (showAddSheet) {
        AddSourceSheet(
            onDismiss = { showAddSheet = false },
            onAdd = { type ->
                vm.addSource(type)
                showAddSheet = false
            },
            onAddImage = {
                showAddSheet = false
                pickImage()
            },
        )
    }

    if (showNewScene) {
        TextPromptDialog(
            title = "New scene",
            initial = "Scene ${project.scenes.size + 1}",
            confirmLabel = "Create",
            onConfirm = { name ->
                vm.createScene(name)
                showNewScene = false
            },
            onDismiss = { showNewScene = false },
        )
    }

    infoDialog?.let { kind ->
        val (title, message) = when (kind) {
            "goLive" -> "Go Live is not in V1" to
                "RTMP and WebRTC streaming are planned for a later milestone. This build is a complete local recording studio: screen capture, scene compositing, audio and MP4 export. The Go Live control will become the streaming entry point when the transport ships."
            else -> "Camera capture is planned" to
                "CameraX capture (front, rear and as an overlay) is not enabled in this build. The source appears as planned so scenes remain compatible when the pipeline ships."
        }
        InfoDialog(title = title, message = message, onDismiss = { infoDialog = null })
    }
}

@Composable
private fun StudioHeader(
    recording: RecordingState,
    preset: VideoPreset,
    batteryPercent: Int,
    batteryCharging: Boolean,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = screen, vertical = group),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VantaWordmark(markSize = 28.dp, textSize = 17, showSlogan = false)
        Spacer(Modifier.weight(1f))
        
        val status = when (recording.phase) {
            RecordingPhase.RECORDING -> StatusState.Recording
            RecordingPhase.PAUSED -> StatusState.Warning
            RecordingPhase.PREPARING -> StatusState.Connecting
            RecordingPhase.STOPPING -> StatusState.Connecting
            RecordingPhase.ERROR -> StatusState.Error
            else -> StatusState.Idle
        }
        val statusText = when (recording.phase) {
            RecordingPhase.RECORDING -> "REC"
            RecordingPhase.PAUSED -> "PAUSED"
            RecordingPhase.PREPARING -> "STARTING"
            RecordingPhase.STOPPING -> "SAVING"
            RecordingPhase.ERROR -> "ERROR"
            else -> "READY"
        }
        VantaStatusChip(text = statusText, state = status)

        Spacer(Modifier.width(xs))
        
        val resolution = if (recording.width > 0 && recording.height > 0) {
            "${recording.height}p${recording.frameRate}"
        } else {
            preset.label
        }
        StatPill(label = "OUT", value = resolution)

        if (batteryPercent >= 0) {
            Spacer(Modifier.width(xs))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(pill))
                    .background(SurfaceHover)
                    .border(1.dp, Border, RoundedCornerShape(pill))
                    .padding(horizontal = group, vertical = xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VantaIcon(Glyph.BATTERY, Modifier.size(14.dp), TextTertiary)
                Spacer(Modifier.width(xxs))
                VantaText(
                    text = "$batteryPercent%${if (batteryCharging) "+" else ""}",
                    style = monoSmall,
                    color = Cyan,
                )
            }
        }

        VantaIconButton(
            onClick = onOpenSettings,
            contentDescription = "Settings",
            variant = IconButtonVariant.Standard,
        ) {
            VantaIcon(Glyph.SETTINGS, Modifier.size(20.dp), TextSecondary)
        }
    }
}

@Composable
private fun PreviewCard(
    scene: Scene?,
    selectedSourceId: String?,
    recording: RecordingState,
    preset: VideoPreset,
    onSelect: (String?) -> Unit,
    onTransform: (String, Float, Float, Float, Float, Float, Float) -> Unit,
    onFullscreen: () -> Unit,
    onEditScene: () -> Unit,
) {
    VantaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaChip(text = "Program", variant = ChipVariant.Info)
            Spacer(Modifier.width(inlineSm))
            VantaText(
                text = scene?.name ?: "No scene",
                style = titleSmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (recording.isActive) {
                VantaStatusChip(text = "REC", state = StatusState.Recording)
                Spacer(Modifier.width(xxs))
            }
            VantaIconButton(
                onClick = onEditScene,
                contentDescription = "Open scene editor",
                variant = IconButtonVariant.Standard,
            ) {
                VantaIcon(Glyph.EDIT, Modifier.size(18.dp), TextSecondary)
            }
            VantaIconButton(
                onClick = onFullscreen,
                contentDescription = "Fullscreen preview",
                variant = IconButtonVariant.Standard,
            ) {
                VantaIcon(Glyph.FULLSCREEN, Modifier.size(18.dp), TextSecondary)
            }
        }
        Spacer(Modifier.height(group))

        if (scene != null) {
            StagePreview(
                scene = scene,
                modifier = Modifier.fillMaxWidth(),
                selectedSourceId = selectedSourceId,
                interactive = true,
                onSelect = { id -> onSelect(id) },
                onTransform = onTransform,
                chrome = true,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(card))
                    .background(Surface),
                contentAlignment = Alignment.Center,
            ) {
                VantaText(text = "Create a scene to begin", style = bodyMedium, color = TextTertiary)
            }
        }

        Spacer(Modifier.height(group))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(inlineSm),
        ) {
            StatPill(label = "Res", value = preset.label, variant = StatVariant.Subtle)
            StatPill(
                label = "FPS",
                value = if (recording.isActive && recording.fps > 0) {
                    recording.fps.toString()
                } else {
                    preset.frameRate.toString()
                },
                accent = Cyan,
                variant = StatVariant.Subtle,
            )
            if (recording.isActive) {
                StatPill(label = "Rate", value = "${recording.bitrateKbps} kb/s", accent = Cyan, variant = StatVariant.Subtle)
                StatPill(label = "Size", value = formatBytes(recording.sizeBytes), variant = StatVariant.Subtle)
            } else {
                StatPill(
                    label = "Layers",
                    value = (scene?.sources?.count { !it.type.isCanvas } ?: 0).toString(),
                    variant = StatVariant.Subtle,
                )
            }
            Spacer(Modifier.weight(1f))
            if (recording.isActive) {
                VantaText(
                    text = formatDuration(recording.elapsedMs),
                    style = monoLarge,
                    color = Live,
                )
            }
        }
    }
}

@Composable
private fun TransportCard(
    recording: RecordingState,
    project: StudioProject,
    preset: VideoPreset,
    streamVm: StreamViewModel,
    streamState: StreamState,
    onStartRecording: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onToggleMute: () -> Unit,
    onGoLive: () -> Unit,
    onCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val isStreaming = streamState.isActive
    val isStreamConfigured = streamVm.validateConfig()

    VantaCard {
        VantaSection(
            title = "Broadcast Controls",
            trailing = {
                val (state, text) = when {
                    isStreaming -> StatusState.Recording to "LIVE"
                    recording.phase == RecordingPhase.RECORDING -> StatusState.Recording to "Live to file"
                    recording.phase == RecordingPhase.PAUSED -> StatusState.Warning to "Paused"
                    recording.phase == RecordingPhase.PREPARING -> StatusState.Connecting to "Starting"
                    recording.phase == RecordingPhase.STOPPING -> StatusState.Connecting to "Finalising"
                    recording.phase == RecordingPhase.ERROR -> StatusState.Error to "Error"
                    streamState.phase == StreamPhase.CONNECTING || streamState.phase == StreamPhase.RECONNECTING -> StatusState.Connecting to "Connecting"
                    streamState.phase == StreamPhase.ERROR -> StatusState.Error to "Stream Error"
                    else -> StatusState.Idle to "Standby"
                }
                VantaStatusChip(text = text, state = state)
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(group),
            ) {
                RecordControl(
                    recording = recording,
                    onClick = if (recording.isActive) onStop else onStartRecording,
                )

                Column(modifier = Modifier.weight(1f)) {
                    val title = when {
                        isStreaming -> "Streaming to ${streamState.health?.statusMessage ?: "server"}"
                        recording.phase == RecordingPhase.RECORDING -> "Recording"
                        recording.phase == RecordingPhase.PAUSED -> "Paused"
                        recording.phase == RecordingPhase.PREPARING -> "Preparing capture"
                        recording.phase == RecordingPhase.STOPPING -> "Saving MP4"
                        recording.phase == RecordingPhase.ERROR -> "Capture error"
                        streamState.phase == StreamPhase.CONNECTING -> "Connecting to stream..."
                        streamState.phase == StreamPhase.RECONNECTING -> "Reconnecting..."
                        streamState.phase == StreamPhase.ERROR -> "Stream error"
                        else -> "Ready"
                    }
                    VantaText(
                        text = title,
                        style = titleMedium,
                        color = when {
                            isStreaming -> Purple
                            recording.phase == RecordingPhase.ERROR -> Live
                            streamState.phase == StreamPhase.ERROR -> Live
                            else -> TextPrimary
                        },
                    )
                    val detail = when {
                        isStreaming -> {
                            val h = streamState.health
                            if (h != null) {
                                "${h.videoBitrateKbps} kbps • ${h.fps} fps • ${h.rttMs}ms RTT • ${formatDuration(streamState.elapsedMs)}"
                            } else {
                                "${formatDuration(streamState.elapsedMs)}"
                            }
                        }
                        recording.phase == RecordingPhase.ERROR ->
                            recording.error ?: "The encoder stopped unexpectedly."
                        recording.isActive ->
                            "${formatDuration(recording.elapsedMs)}  •  ${recording.width}×${recording.height} @ ${recording.frameRate}fps"
                        streamState.phase == StreamPhase.ERROR ->
                            streamState.error ?: "Stream connection failed"
                        else ->
                            "${preset.label} • ${project.settings.audioSource.label} • ${project.settings.audioBitrateKbps} kbps"
                    }
                    VantaText(
                        text = detail,
                        style = bodySmall,
                        color = TextTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (recording.isBusy || streamState.phase == StreamPhase.CONNECTING || streamState.phase == StreamPhase.RECONNECTING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = if (isStreaming || streamState.phase == StreamPhase.CONNECTING) Purple else Cyan,
                        strokeWidth = 2.dp,
                    )
                }
            }

            if (recording.phase == RecordingPhase.ERROR) {
                Spacer(Modifier.height(group))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VantaText(
                        text = recording.error ?: "Unknown capture error",
                        style = bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    VantaButton(
                        text = "Dismiss",
                        onClick = onDismissError,
                        variant = ButtonVariant.Ghost,
                        size = ButtonSize.Small,
                    )
                }
            }
            if (streamState.phase == StreamPhase.ERROR) {
                Spacer(Modifier.height(group))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VantaText(
                        text = streamState.error ?: "Unknown stream error",
                        style = bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    VantaButton(
                        text = "Dismiss",
                        onClick = { streamVm.dismissStreamError() },
                        variant = ButtonVariant.Ghost,
                        size = ButtonSize.Small,
                    )
                }
            }

            Spacer(Modifier.height(group))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(inlineSm),
            ) {
                VantaIconButton(
                    onClick = if (recording.phase == RecordingPhase.PAUSED) onResume else onPause,
                    enabled = recording.isActive,
                    variant = if (recording.phase == RecordingPhase.PAUSED) IconButtonVariant.Tonal else IconButtonVariant.Standard,
                    contentDescription = if (recording.phase == RecordingPhase.PAUSED) "Resume" else "Pause",
                ) {
                    VantaIcon(
                        if (recording.phase == RecordingPhase.PAUSED) Glyph.PLAY else Glyph.PAUSE,
                        Modifier.size(20.dp),
                        if (recording.phase == RecordingPhase.PAUSED) Warning else TextSecondary,
                    )
                }
                VantaIconButton(
                    onClick = onToggleMute,
                    enabled = recording.isActive && recording.audioEnabled,
                    variant = if (recording.muted) IconButtonVariant.Destructive else IconButtonVariant.Tonal,
                    contentDescription = if (recording.muted) "Unmute" else "Mute",
                ) {
                    VantaIcon(
                        if (recording.muted) Glyph.MIC_OFF else Glyph.MIC,
                        Modifier.size(20.dp),
                        if (recording.muted) Live else Success,
                    )
                }
                VantaIconButton(
                    onClick = onCamera,
                    enabled = !recording.isRunningOrBusy && !isStreaming,
                    variant = IconButtonVariant.Standard,
                    contentDescription = "Camera",
                ) {
                    VantaIcon(Glyph.CAMERA, Modifier.size(20.dp), TextSecondary)
                }
                VantaIconButton(
                    onClick = onOpenSettings,
                    enabled = !recording.isRunningOrBusy && !isStreaming,
                    variant = IconButtonVariant.Standard,
                    contentDescription = "Setup",
                ) {
                    VantaIcon(Glyph.SETTINGS, Modifier.size(20.dp), TextSecondary)
                }
                VantaIconButton(
                    onClick = if (isStreaming) { streamVm.stopStreaming() } else onStop,
                    enabled = recording.isActive || isStreaming,
                    variant = IconButtonVariant.Destructive,
                    contentDescription = if (isStreaming) "Stop Stream" else "Stop",
                ) {
                    VantaIcon(Glyph.STOP, Modifier.size(20.dp), Live)
                }
            }

            Spacer(Modifier.height(group))

            // Stream transport controls (replaces Go Live button)
            StreamTransportControls(
                vm = streamVm,
                onOpenStreamSettings = { onOpenSettings() },
            )

            Spacer(Modifier.height(xs))
            if (!isStreamConfigured) {
                VantaText(
                    text = "Configure stream in Stream tab to enable Go Live",
                    style = labelSmall,
                    color = TextDisabled,
                )
            }
        }
    }
}

@Composable
private fun RecordControl(recording: RecordingState, onClick: () -> Unit) {
    val active = recording.isActive
    val busy = recording.isBusy
    
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(
                if (active) {
                    Brush.radialGradient(
                        colors = listOf(Live.copy(alpha = 0.9f), Live.copy(alpha = 0.3f)),
                        center = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(Purple, PurpleElectric, Cyan),
                        start = androidx.compose.ui.geometry.Offset(0f, 0.5f),
                        end = androidx.compose.ui.geometry.Offset(1f, 0.5f),
                    )
                },
            )
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            busy -> CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = TextInverse,
                strokeWidth = 2.dp,
            )
            active -> VantaIcon(Glyph.STOP, Modifier.size(24.dp), TextInverse)
            else -> VantaIcon(Glyph.RECORD, Modifier.size(26.dp), TextInverse)
        }
    }
}

@Composable
private fun SceneSelector(
    project: StudioProject,
    onActivate: (String) -> Unit,
    onAdd: () -> Unit,
) {
    VantaSection(title = "Scenes") {
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(inlineSm),
        ) {
            items(project.scenes, key = { it.id }) { scene ->
                SceneChip(
                    scene = scene,
                    active = scene.id == project.activeSceneId,
                    onClick = { onActivate(scene.id) },
                )
            }
            item {
                VantaIconButton(
                    onClick = onAdd,
                    variant = IconButtonVariant.Ghost,
                    size = IconButtonSize.Large,
                    contentDescription = "Add new scene",
                ) {
                    VantaIcon(Glyph.ADD, Modifier.size(24.dp), Cyan)
                }
            }
        }
    }
}

@Composable
private fun SceneChip(scene: Scene, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(card))
            .background(if (active) Purple.copy(alpha = 0.12f) else Surface)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) Purple else Border,
                shape = RoundedCornerShape(card),
            )
            .clickable(onClick = onClick)
            .padding(inlineSm),
    ) {
        StagePreview(
            scene = scene,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(xs))
        VantaText(
            text = scene.name,
            style = labelMedium,
            color = if (active) TextPrimary else TextSecondary,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        VantaText(
            text = "${scene.sources.count { !it.type.isCanvas }} layers",
            style = monoTiny,
            color = TextDisabled,
        )
    }
}

@Composable
private fun SourcesPanel(
    scene: Scene?,
    selectedSourceId: String?,
    onSelect: (String?) -> Unit,
    onToggleVisible: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onMove: (Int, Int) -> Unit,
    onAdd: () -> Unit,
) {
    VantaSection(title = "Sources") {
        if (scene == null) {
            VantaText(text = "No active scene", style = bodyMedium, color = TextTertiary)
            return@VantaSection
        }

        val displaySources = scene.sources.filterNot { it.type.isCanvas }.reversed()
        val canvas = scene.sources.firstOrNull { it.type.isCanvas }

        if (canvas != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(SourceType.SCREEN)
                Spacer(Modifier.width(inlineSm))
                Column(modifier = Modifier.weight(1f)) {
                    VantaText(text = "Screen Capture", style = labelLarge, color = TextPrimary)
                    VantaText(text = "Fixed program canvas", style = labelSmall, color = TextDisabled)
                }
                VantaIcon(Glyph.LOCK, Modifier.size(16.dp), TextDisabled)
            }
        }

        if (displaySources.isEmpty()) {
            VantaText(
                text = "No overlays yet. Add text, a colour, a shape or an image.",
                style = bodySmall,
                color = TextTertiary,
                modifier = Modifier.padding(vertical = group).fillMaxWidth(),
            )
        }

        displaySources.forEachIndexed { displayIndex, source ->
            SourceRow(
                source = source,
                selected = source.id == selectedSourceId,
                canMoveUp = displayIndex > 0,
                canMoveDown = displayIndex < displaySources.lastIndex,
                onClick = { onSelect(source.id) },
                onVisible = { onToggleVisible(source.id, !source.visible) },
                onLock = { onToggleLock(source.id, !source.locked) },
                onMoveUp = { onMove(displayIndex, displayIndex - 1) },
                onMoveDown = { onMove(displayIndex, displayIndex + 1) },
            )
        }

        Spacer(Modifier.height(group))

        VantaIconButton(
            onClick = onAdd,
            variant = IconButtonVariant.Ghost,
            size = IconButtonSize.Medium,
            contentDescription = "Add source",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                VantaIcon(Glyph.ADD, Modifier.size(16.dp), Cyan)
                Spacer(Modifier.width(xs))
                VantaText(text = "Add source", style = labelMedium, color = Cyan)
            }
        }
    }
}

@Composable
private fun SourceRow(
    source: SourceConfig,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onVisible: () -> Unit,
    onLock: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(md))
            .background(if (selected) Purple.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = xs, horizontal = xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceTypeBadge(source.type, size = 28.dp)
        Spacer(Modifier.width(inlineSm))
        Column(modifier = Modifier.weight(1f)) {
            VantaText(
                text = source.name,
                style = labelMedium,
                color = if (source.visible) TextPrimary else TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            VantaText(text = source.type.title, style = labelSmall, color = TextDisabled)
        }
        VantaIconButton(
            onClick = onVisible,
            enabled = true,
            variant = if (source.visible) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
            contentDescription = if (source.visible) "Hide ${source.name}" else "Show ${source.name}",
        ) {
            VantaIcon(if (source.visible) Glyph.EYE else Glyph.EYE_OFF, Modifier.size(18.dp), if (source.visible) Cyan else TextTertiary)
        }
        VantaIconButton(
            onClick = onLock,
            enabled = true,
            variant = if (source.locked) IconButtonVariant.Tonal else IconButtonVariant.Ghost,
            contentDescription = if (source.locked) "Unlock ${source.name}" else "Lock ${source.name}",
        ) {
            VantaIcon(if (source.locked) Glyph.LOCK else Glyph.UNLOCK, Modifier.size(18.dp), if (source.locked) Cyan else TextTertiary)
        }
        VantaIconButton(
            onClick = onMoveUp,
            enabled = canMoveUp,
            variant = IconButtonVariant.Standard,
            contentDescription = "Move ${source.name} up",
        ) {
            VantaIcon(Glyph.ARROW_UP, Modifier.size(16.dp), TextSecondary)
        }
        VantaIconButton(
            onClick = onMoveDown,
            enabled = canMoveDown,
            variant = IconButtonVariant.Standard,
            contentDescription = "Move ${source.name} down",
        ) {
            VantaIcon(Glyph.ARROW_DOWN, Modifier.size(16.dp), TextSecondary)
        }
    }
}

@Composable
private fun AudioMixerCard(
    project: StudioProject,
    recording: RecordingState,
    level: Float,
    onToggleMute: () -> Unit,
    onGain: (Float) -> Unit,
    onOpenSettings: () -> Unit,
) {
    VantaSection(
        title = "Audio Mixer",
        trailing = {
            VantaStatusChip(
                text = if (recording.isActive && recording.audioEnabled) "Recording" else "Monitor",
                state = if (recording.isActive && recording.audioEnabled) StatusState.Recording else StatusState.Idle,
            )
        },
    ) {
        if (project.settings.audioSource == AudioSource.NONE) {
            InfoBanner(
                message = "Audio is off. Enable the microphone or system audio in Settings.",
                variant = InfoVariant.Info,
            )
            Spacer(Modifier.height(group))
            VantaButton(
                text = "Audio settings",
                onClick = onOpenSettings,
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
            )
            return@VantaSection
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                VantaText(
                    text = when (project.settings.audioSource) {
                        AudioSource.INTERNAL -> "System Audio"
                        else -> "Microphone"
                    },
                    style = labelLarge,
                    color = TextPrimary,
                )
                VantaText(
                    text = "${project.settings.audioBitrateKbps} kbps AAC • ${project.settings.micGain.times(100).roundToInt()}% gain",
                    style = labelSmall,
                    color = TextTertiary,
                )
            }
            VantaIconButton(
                onClick = onToggleMute,
                enabled = recording.isActive && recording.audioEnabled,
                variant = if (recording.muted) IconButtonVariant.Destructive else IconButtonVariant.Tonal,
                contentDescription = if (recording.muted) "Unmute" else "Mute",
            ) {
                VantaIcon(
                    if (recording.muted) Glyph.MIC_OFF else Glyph.MIC,
                    Modifier.size(20.dp),
                    if (recording.muted) Live else Success,
                )
            }
        }

        Spacer(Modifier.height(group))

        AudioMeter(level = level, modifier = Modifier.fillMaxWidth())

        Spacer(Modifier.height(group))

        VantaSlider(
            label = "Input Gain",
            value = project.settings.micGain,
            valueRange = 0f..2f,
            onValueChange = onGain,
            valueLabel = "${(project.settings.micGain * 100).roundToInt()}%",
            accentColor = PurpleElectric,
        )

        if (project.settings.audioSource == AudioSource.INTERNAL) {
            Spacer(Modifier.height(group))
            InfoBanner(
                message = "System audio uses Android playback capture. Apps must allow capture; some games and DRM media will be silent.",
                variant = InfoVariant.Warning,
            )
        } else if (!recording.isRunningOrBusy) {
            Spacer(Modifier.height(inline))
            VantaText(
                text = "Meter is measured live while idle and while recording.",
                style = labelSmall,
                color = TextDisabled,
            )
        }
    }
}

@Composable
private fun PerformanceCard(
    stats: com.vanta.live.ui.components.DeviceStats,
    report: String,
) {
    VantaSection(
        title = "Performance",
        trailing = { VantaChip(text = "Measured", variant = ChipVariant.Info) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(inlineSm),
        ) {
            StatPill(label = "UI", value = "${stats.uiFps} fps", accent = Cyan, variant = StatVariant.Subtle)
            StatPill(label = "RAM", value = "${stats.usedRamPercent}%", variant = StatVariant.Subtle)
            StatPill(label = "Free", value = formatBytes(stats.freeStorageBytes), variant = StatVariant.Subtle)
        }

        Spacer(Modifier.height(group))

        val encoder = report.lineSequence()
            .firstOrNull { it.startsWith("Video encoder") }
            ?.substringAfter(": ")
            ?: "Unknown encoder"
        VantaText(
            text = encoder,
            style = monoSmall,
            color = TextTertiary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}