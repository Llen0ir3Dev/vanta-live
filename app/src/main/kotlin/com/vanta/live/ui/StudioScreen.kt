package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.model.AudioSource
import com.vanta.live.model.Scene
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceType
import com.vanta.live.model.StudioProject
import com.vanta.live.model.VideoPreset
import com.vanta.live.recording.AudioLevelBus
import com.vanta.live.recording.RecordingPhase
import com.vanta.live.recording.RecordingState
import com.vanta.live.ui.components.AudioMeter
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.GradientActionButton
import com.vanta.live.ui.components.InfoNote
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.SourceTypeBadge
import com.vanta.live.ui.components.StatPill
import com.vanta.live.ui.components.StatusPill
import com.vanta.live.ui.components.ToolButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.components.VantaSlider
import com.vanta.live.ui.components.VantaWordmark
import com.vanta.live.ui.components.formatBytes
import com.vanta.live.ui.components.formatDuration
import com.vanta.live.ui.components.percentString
import com.vanta.live.ui.components.rememberDeviceStats
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaGradients
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSuccess
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceHigh
import com.vanta.live.ui.theme.VantaText
import com.vanta.live.ui.theme.VantaWarning
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    vm: StudioViewModel,
    selectedSourceId: String?,
    onSelectSource: (String?) -> Unit,
    onEditScene: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartRecording: () -> Unit,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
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
        Column(Modifier.fillMaxSize()) {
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
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.3f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            onStartRecording = onStartRecording,
                            onPause = vm::pauseRecording,
                            onResume = vm::resumeRecording,
                            onStop = vm::stopRecording,
                            onToggleMute = vm::toggleRecordingMute,
                            onGoLive = { infoDialog = "goLive" },
                            onCamera = { infoDialog = "camera" },
                            onOpenSettings = onOpenSettings,
                            onDismissError = vm::dismissRecordingError,
                        )
                        SceneSelector(
                            project = project,
                            onActivate = vm::setActiveScene,
                            onAdd = { showNewScene = true },
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        InfoNote(
                            text = "Screen recording captures the whole display. Keep VANTA on screen while recording to include these overlays in the video.",
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = 20.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            onStartRecording = onStartRecording,
                            onPause = vm::pauseRecording,
                            onResume = vm::resumeRecording,
                            onStop = vm::stopRecording,
                            onToggleMute = vm::toggleRecordingMute,
                            onGoLive = { infoDialog = "goLive" },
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
                    item {
                        InfoNote(
                            text = "Screen recording captures the whole display. Keep VANTA on screen while recording to include these overlays in the video.",
                        )
                    }
                }
            }
        }
    }

    if (fullscreen && scene != null) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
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
                        .padding(horizontal = 6.dp),
                )
                VantaIconButton(
                    glyph = Glyph.CLOSE,
                    contentDescription = "Close fullscreen preview",
                    onClick = { fullscreen = false },
                    tint = VantaText,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                )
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
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VantaWordmark(markSize = 28.dp, textSize = 17, showSlogan = false)
        Spacer(Modifier.weight(1f))
        val status = when (recording.phase) {
            RecordingPhase.RECORDING -> "REC" to VantaLive
            RecordingPhase.PAUSED -> "PAUSED" to VantaWarning
            RecordingPhase.PREPARING -> "STARTING" to VantaCyan
            RecordingPhase.STOPPING -> "SAVING" to VantaCyan
            RecordingPhase.ERROR -> "ERROR" to VantaLive
            else -> "READY" to VantaCyan
        }
        StatusPill(text = status.first, color = status.second)
        Spacer(Modifier.width(6.dp))
        val resolution = if (recording.width > 0 && recording.height > 0) {
            "${recording.height}p${recording.frameRate}"
        } else {
            preset.label
        }
        StatPill(label = "OUT", value = resolution)
        if (batteryPercent >= 0) {
            Spacer(Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(VantaSurfaceHigh.copy(alpha = 0.65f))
                    .border(1.dp, VantaBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VantaIcon(Glyph.BATTERY, Modifier.size(14.dp), VantaMuted)
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "$batteryPercent%${if (batteryCharging) "+" else ""}",
                    color = VantaCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        VantaIconButton(
            glyph = Glyph.SETTINGS,
            contentDescription = "Settings",
            onClick = onOpenSettings,
        )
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
    VantaPanel(contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniChip(text = "Program", color = VantaCyan)
            Spacer(Modifier.width(8.dp))
            Text(
                text = scene?.name ?: "No scene",
                color = VantaText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (recording.isActive) {
                MiniChip(text = "REC", color = VantaLive)
                Spacer(Modifier.width(4.dp))
            }
            VantaIconButton(
                glyph = Glyph.EDIT,
                contentDescription = "Open scene editor",
                onClick = onEditScene,
            )
            VantaIconButton(
                glyph = Glyph.FULLSCREEN,
                contentDescription = "Fullscreen preview",
                onClick = onFullscreen,
            )
        }
        Spacer(Modifier.height(8.dp))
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
                    .clip(RoundedCornerShape(14.dp))
                    .background(VantaSurface),
                contentAlignment = Alignment.Center,
            ) {
                Text("Create a scene to begin", color = VantaMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatPill(label = "Res", value = preset.label)
            StatPill(
                label = "FPS",
                value = if (recording.isActive && recording.fps > 0) {
                    recording.fps.toString()
                } else {
                    preset.frameRate.toString()
                },
                accent = VantaCyan,
            )
            if (recording.isActive) {
                StatPill(label = "Rate", value = "${recording.bitrateKbps} kb/s", accent = VantaCyan)
                StatPill(label = "Size", value = formatBytes(recording.sizeBytes))
            } else {
                StatPill(
                    label = "Layers",
                    value = (scene?.sources?.count { !it.type.isCanvas } ?: 0).toString(),
                )
            }
            Spacer(Modifier.weight(1f))
            if (recording.isActive) {
                Text(
                    text = formatDuration(recording.elapsedMs),
                    color = VantaLive,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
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
    VantaPanel {
        SectionLabel(
            text = "Broadcast controls",
            trailing = {
                when (recording.phase) {
                    RecordingPhase.RECORDING -> MiniChip(text = "Live to file", color = VantaLive)
                    RecordingPhase.PAUSED -> MiniChip(text = "Paused", color = VantaWarning)
                    RecordingPhase.PREPARING -> MiniChip(text = "Starting", color = VantaCyan)
                    RecordingPhase.STOPPING -> MiniChip(text = "Finalising", color = VantaCyan)
                    RecordingPhase.ERROR -> MiniChip(text = "Error", color = VantaLive)
                    else -> MiniChip(text = "Standby", color = VantaMuted)
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecordControl(
                recording = recording,
                onClick = if (recording.isActive) onStop else onStartRecording,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val title = when (recording.phase) {
                    RecordingPhase.RECORDING -> "Recording"
                    RecordingPhase.PAUSED -> "Paused"
                    RecordingPhase.PREPARING -> "Preparing capture"
                    RecordingPhase.STOPPING -> "Saving MP4"
                    RecordingPhase.ERROR -> "Capture error"
                    else -> "Ready to record"
                }
                Text(
                    text = title,
                    color = if (recording.phase == RecordingPhase.ERROR) VantaLive else VantaText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val detail = when {
                    recording.phase == RecordingPhase.ERROR ->
                        recording.error ?: "The encoder stopped unexpectedly."
                    recording.isActive ->
                        "${formatDuration(recording.elapsedMs)}  •  ${recording.width}×${recording.height} @ ${recording.frameRate}fps"
                    else ->
                        "${preset.label} • ${project.settings.audioSource.label} • ${project.settings.audioBitrateKbps} kbps"
                }
                Text(
                    text = detail,
                    color = VantaMuted,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (recording.isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = VantaCyan,
                    strokeWidth = 2.dp,
                )
            }
        }
        if (recording.phase == RecordingPhase.ERROR) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = recording.error ?: "Unknown capture error",
                    color = VantaMuted,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                )
                com.vanta.live.ui.components.VantaButton(
                    text = "Dismiss",
                    onClick = onDismissError,
                    primary = false,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ToolButton(
                glyph = if (recording.phase == RecordingPhase.PAUSED) Glyph.PLAY else Glyph.PAUSE,
                label = if (recording.phase == RecordingPhase.PAUSED) "Resume" else "Pause",
                onClick = if (recording.phase == RecordingPhase.PAUSED) onResume else onPause,
                enabled = recording.isActive,
                active = recording.phase == RecordingPhase.PAUSED,
                accent = VantaWarning,
            )
            ToolButton(
                glyph = if (recording.muted) Glyph.MIC_OFF else Glyph.MIC,
                label = if (recording.muted) "Unmute" else "Mute",
                onClick = onToggleMute,
                enabled = recording.isActive && recording.audioEnabled,
                active = recording.muted,
                accent = VantaLive,
            )
            ToolButton(
                glyph = Glyph.CAMERA,
                label = "Camera",
                onClick = onCamera,
                enabled = !recording.isRunningOrBusy,
            )
            ToolButton(
                glyph = Glyph.SETTINGS,
                label = "Setup",
                onClick = onOpenSettings,
                enabled = !recording.isRunningOrBusy,
            )
            ToolButton(
                glyph = Glyph.STOP,
                label = "Stop",
                onClick = onStop,
                enabled = recording.isActive,
                accent = VantaLive,
            )
        }
        Spacer(Modifier.height(10.dp))
        GradientActionButton(
            text = "Go Live",
            onClick = onGoLive,
            glyph = Glyph.SIGNAL,
            badge = "PLANNED",
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = "Local recording is fully functional. RTMP/WebRTC streaming arrives in a later milestone.",
            color = VantaFaint,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun RecordControl(recording: RecordingState, onClick: () -> Unit) {
    val active = recording.isActive
    val busy = recording.isBusy
    Box(
        modifier = Modifier
            .size(62.dp)
            .clip(CircleShape)
            .background(
                if (active) {
                    Brush.radialGradient(VantaGradients.live)
                } else {
                    Brush.linearGradient(VantaGradients.action)
                },
            )
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            busy -> CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                color = Color(0xFF10041C),
                strokeWidth = 2.dp,
            )
            active -> VantaIcon(Glyph.STOP, Modifier.size(22.dp), Color.White)
            else -> VantaIcon(Glyph.RECORD, Modifier.size(24.dp), Color(0xFF10041C))
        }
    }
}

@Composable
private fun SceneSelector(
    project: StudioProject,
    onActivate: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Column {
        SectionLabel(text = "Scenes")
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(project.scenes, key = { it.id }) { scene ->
                SceneChip(
                    scene = scene,
                    active = scene.id == project.activeSceneId,
                    onClick = { onActivate(scene.id) },
                )
            }
            item {
                Column(
                    modifier = Modifier
                        .width(104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VantaSurface)
                        .border(1.dp, VantaBorder, RoundedCornerShape(12.dp))
                        .clickable(onClick = onAdd)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VantaSurfaceHigh.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        VantaIcon(Glyph.ADD, Modifier.size(20.dp), VantaCyan)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text("New scene", color = VantaMuted, fontSize = 10.sp)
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) VantaPurple.copy(alpha = 0.16f) else VantaSurface)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) VantaPurple else VantaBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(7.dp),
    ) {
        StagePreview(
            scene = scene,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = scene.name,
            color = if (active) VantaText else VantaMuted,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${scene.sources.count { !it.type.isCanvas }} layers",
            color = VantaFaint,
            fontSize = 8.sp,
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
    VantaPanel {
        SectionLabel(
            text = "Sources",
            trailing = { MiniChip(text = scene?.name ?: "No scene", color = VantaMuted) },
        )
        Spacer(Modifier.height(6.dp))
        if (scene == null) {
            Text("No active scene", color = VantaMuted, fontSize = 11.sp)
            return@VantaPanel
        }
        val displaySources = scene.sources.filterNot { it.type.isCanvas }.reversed()
        val canvas = scene.sources.firstOrNull { it.type.isCanvas }
        if (canvas != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceTypeBadge(SourceType.SCREEN)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Screen Capture", color = VantaText, fontSize = 12.sp)
                    Text("Fixed program canvas", color = VantaFaint, fontSize = 9.sp)
                }
                VantaIcon(Glyph.LOCK, Modifier.size(13.dp), VantaFaint)
            }
        }
        if (displaySources.isEmpty()) {
            Text(
                text = "No overlays yet. Add text, a colour, a shape or an image.",
                color = VantaMuted,
                fontSize = 10.sp,
                modifier = Modifier.padding(vertical = 8.dp),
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
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, VantaBorder, RoundedCornerShape(10.dp))
                .clickable(onClick = onAdd)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaIcon(Glyph.ADD, Modifier.size(14.dp), VantaCyan)
            Spacer(Modifier.width(5.dp))
            Text("Add source", color = VantaCyan, fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VantaPurple.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceTypeBadge(source.type)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = source.name,
                color = if (source.visible) VantaText else VantaMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = source.type.title,
                color = VantaFaint,
                fontSize = 8.sp,
            )
        }
        VantaIconButton(
            glyph = if (source.visible) Glyph.EYE else Glyph.EYE_OFF,
            contentDescription = if (source.visible) "Hide ${source.name}" else "Show ${source.name}",
            onClick = onVisible,
            size = 28.dp,
            active = source.visible,
        )
        VantaIconButton(
            glyph = if (source.locked) Glyph.LOCK else Glyph.UNLOCK,
            contentDescription = if (source.locked) "Unlock ${source.name}" else "Lock ${source.name}",
            onClick = onLock,
            size = 28.dp,
        )
        VantaIconButton(
            glyph = Glyph.ARROW_UP,
            contentDescription = "Bring ${source.name} forward",
            onClick = onMoveUp,
            size = 26.dp,
            enabled = canMoveUp,
        )
        VantaIconButton(
            glyph = Glyph.ARROW_DOWN,
            contentDescription = "Send ${source.name} backward",
            onClick = onMoveDown,
            size = 26.dp,
            enabled = canMoveDown,
        )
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
    VantaPanel {
        SectionLabel(
            text = "Audio mixer",
            trailing = {
                MiniChip(
                    text = if (recording.isActive && recording.audioEnabled) "Recording" else "Monitor",
                    color = if (recording.isActive && recording.audioEnabled) VantaSuccess else VantaMuted,
                )
            },
        )
        Spacer(Modifier.height(8.dp))
        if (project.settings.audioSource == AudioSource.NONE) {
            InfoNote(text = "Audio is off. Enable the microphone or system audio in Settings.")
            Spacer(Modifier.height(8.dp))
            com.vanta.live.ui.components.VantaButton(
                text = "Audio settings",
                onClick = onOpenSettings,
                primary = false,
            )
            return@VantaPanel
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (project.settings.audioSource) {
                        AudioSource.INTERNAL -> "System audio"
                        else -> "Microphone"
                    },
                    color = VantaText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${project.settings.audioBitrateKbps} kbps AAC • ${project.settings.micGain.times(100).roundToInt()}% gain",
                    color = VantaMuted,
                    fontSize = 9.sp,
                )
            }
            VantaIconButton(
                glyph = if (recording.muted) Glyph.MIC_OFF else Glyph.MIC,
                contentDescription = if (recording.muted) "Unmute" else "Mute",
                onClick = onToggleMute,
                enabled = recording.isActive && recording.audioEnabled,
                active = !recording.muted,
                tint = if (recording.muted) VantaLive else VantaSuccess,
            )
        }
        Spacer(Modifier.height(6.dp))
        AudioMeter(level = level, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        VantaSlider(
            label = "Input gain",
            value = project.settings.micGain,
            valueRange = 0f..2f,
            onValueChange = onGain,
            valueLabel = "${(project.settings.micGain * 100).roundToInt()}%",
        )
        if (project.settings.audioSource == AudioSource.INTERNAL) {
            Spacer(Modifier.height(6.dp))
            InfoNote(
                text = "System audio uses Android playback capture. Apps must allow capture; some games and DRM media will be silent.",
            )
        } else if (!recording.isRunningOrBusy) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Meter is measured live while idle and while recording.",
                color = VantaFaint,
                fontSize = 9.sp,
            )
        }
    }
}

@Composable
private fun PerformanceCard(
    stats: com.vanta.live.ui.components.DeviceStats,
    report: String,
) {
    VantaPanel {
        SectionLabel(
            text = "Performance",
            trailing = { MiniChip(text = "Measured", color = VantaCyan) },
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatPill(label = "UI", value = "${stats.uiFps} fps", accent = VantaCyan)
            StatPill(label = "RAM", value = "${stats.usedRamPercent}%")
            StatPill(label = "Free", value = formatBytes(stats.freeStorageBytes))
        }
        Spacer(Modifier.height(8.dp))
        val encoder = report.lineSequence()
            .firstOrNull { it.startsWith("Video encoder") }
            ?.substringAfter(": ")
            ?: "Unknown encoder"
        Text(
            text = encoder,
            color = VantaMuted,
            fontSize = 9.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
