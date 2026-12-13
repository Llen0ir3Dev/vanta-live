package com.vanta.live.ui.live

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.auth.ApiResult
import com.vanta.live.auth.CreatedBroadcast
import com.vanta.live.auth.LiveStreamDraft
import com.vanta.live.auth.StreamAspect
import com.vanta.live.auth.StreamPrivacy
import com.vanta.live.model.Scene
import com.vanta.live.model.StudioProject
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.live.NewLivestreamScreen
import com.vanta.live.ui.live.LiveControlScreen
import com.vanta.live.ui.scenes.SceneStage
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

/**
 * Studio Live screen - the main streaming control interface.
 * 
 * This screen provides:
 * - Live preview of the active scene
 * - Current streaming destination and status
 * - Connection status indicators
 * - Audio monitoring with level meters
 * - Microphone controls
 * - Stream quality and bitrate information
 * - Live chat access
 * - Stream title/description summary
 * - Start/End Live controls
 */
@Composable
fun StudioLiveScreen(
    studioVm: com.vanta.live.ui.StudioViewModel,
    authVm: com.vanta.live.auth.AuthViewModel,
    project: StudioProject,
    settings: com.vanta.live.data.AppSettings,
    onBack: () -> Unit,
    onNewLivestream: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // State for live broadcast
    var liveState by remember { mutableStateOf<LiveState>(LiveState.Idle) }
    var createdBroadcast by remember { mutableStateOf<CreatedBroadcast?>(null) }
    var creating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    var ending by remember { mutableStateOf(false) }
    var endError by remember { mutableStateOf<String?>(null) }
    var showPreviewFullscreen by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var selectedDestination by remember { mutableStateOf(StreamDestination.YouTube) }

    val activeScene = project.activeScene

    // Stream health monitoring (simulated for now - would connect to real streaming engine)
    var streamHealth by remember { mutableStateOf(StreamHealth()) }
    
    LaunchedEffect(liveState) {
        if (liveState is LiveState.Live) {
            // Simulate stream health updates
            scope.launch {
                while (liveState is LiveState.Live) {
                    streamHealth = StreamHealth(
                        bitrateKbps = (3500..5000).random(),
                        fps = (28..30).random().toFloat(),
                        rttMs = (20..80).random(),
                        droppedFrames = (0..5).random(),
                        connected = true,
                    )
                    kotlinx.coroutines.delay(2000)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar with stream status
        StudioLiveTopBar(
            liveState = liveState,
            streamHealth = streamHealth,
            selectedDestination = selectedDestination,
            onDestinationChange = { selectedDestination = it },
            onSettings = { /* TODO: open streaming settings */ },
            onBack = onBack,
        )

        // Main content area
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth > 620.dp
            
            if (wide) {
                // Tablet/landscape layout - side by side
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.5f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Live preview
                        LivePreviewCard(
                            scene = activeScene,
                            liveState = liveState,
                            streamHealth = streamHealth,
                            onFullscreen = { showPreviewFullscreen = true },
                            aspect = settings.preferredAspect,
                        )

                        // Stream info and controls
                        StreamInfoCard(
                            broadcast = createdBroadcast,
                            liveState = liveState,
                            selectedDestination = selectedDestination,
                            onOpenChat = { showChat = true },
                        )

                        // Audio mixer
                        AudioMixerLiveCard(
                            project = project,
                            liveState = liveState,
                            streamHealth = streamHealth,
                        )

                        // Stream controls
                        StreamControlsCard(
                            liveState = liveState,
                            creating = creating,
                            createError = createError,
                            ending = ending,
                            endError = endError,
                            onCreateBroadcast = {
                                creating = true
                                createError = null
                                scope.launch {
                                    val draft = LiveStreamDraft(
                                        title = "Live Stream",
                                        description = "Streaming with VANTA Live",
                                        privacy = StreamPrivacy.UNLISTED,
                                        aspect = settings.preferredAspect,
                                        sceneId = activeScene?.id,
                                    )
                                    when (val result = authVm.youtube.createBroadcast(draft)) {
                                        is ApiResult.Success -> {
                                            createdBroadcast = result.value
                                            liveState = LiveState.Live(result.value)
                                        }
                                        is ApiResult.Failure -> createError = result.message
                                    }
                                    creating = false
                                }
                            },
                            onEndBroadcast = {
                                val broadcast = createdBroadcast ?: return@StreamControlsCard
                                ending = true
                                endError = null
                                scope.launch {
                                    when (val result = authVm.youtube.endBroadcast(broadcast.broadcastId)) {
                                        is ApiResult.Success -> {
                                            liveState = LiveState.Idle
                                            createdBroadcast = null
                                        }
                                        is ApiResult.Failure -> endError = result.message
                                    }
                                    ending = false
                                }
                            },
                            onNewStream = onNewLivestream,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Scene selector
                        SceneSelectorLiveCard(
                            project = project,
                            activeSceneId = project.activeSceneId,
                            onSelectScene = { sceneId ->
                                studioVm.setActiveScene(sceneId)
                            },
                        )

                        // Connection status
                        ConnectionStatusCard(
                            streamHealth = streamHealth,
                            liveState = liveState,
                            selectedDestination = selectedDestination,
                        )

                        // Stream quality
                        StreamQualityCard(
                            streamHealth = streamHealth,
                            settings = settings,
                        )

                        // Quick actions
                        QuickActionsCard(
                            liveState = liveState,
                            onToggleMic = { /* TODO */ },
                            onToggleCamera = { /* TODO */ },
                            onToggleScreenCapture = { /* TODO */ },
                        )
                    }
                }
            } else {
                // Phone/portrait layout - stacked
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 8.dp,
                        bottom = 20.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        LivePreviewCard(
                            scene = activeScene,
                            liveState = liveState,
                            streamHealth = streamHealth,
                            onFullscreen = { showPreviewFullscreen = true },
                            aspect = settings.preferredAspect,
                        )
                    }
                    item {
                        StreamInfoCard(
                            broadcast = createdBroadcast,
                            liveState = liveState,
                            selectedDestination = selectedDestination,
                            onOpenChat = { showChat = true },
                        )
                    }
                    item {
                        AudioMixerLiveCard(
                            project = project,
                            liveState = liveState,
                            streamHealth = streamHealth,
                        )
                    }
                    item {
                        SceneSelectorLiveCard(
                            project = project,
                            activeSceneId = project.activeSceneId,
                            onSelectScene = { sceneId ->
                                studioVm.setActiveScene(sceneId)
                            },
                        )
                    }
                    item {
                        ConnectionStatusCard(
                            streamHealth = streamHealth,
                            liveState = liveState,
                            selectedDestination = selectedDestination,
                        )
                    }
                    item {
                        StreamQualityCard(
                            streamHealth = streamHealth,
                            settings = settings,
                        )
                    }
                    item {
                        StreamControlsCard(
                            liveState = liveState,
                            creating = creating,
                            createError = createError,
                            ending = ending,
                            endError = endError,
                            onCreateBroadcast = {
                                creating = true
                                createError = null
                                scope.launch {
                                    val draft = LiveStreamDraft(
                                        title = "Live Stream",
                                        description = "Streaming with VANTA Live",
                                        privacy = StreamPrivacy.UNLISTED,
                                        aspect = settings.preferredAspect,
                                        sceneId = activeScene?.id,
                                    )
                                    when (val result = authVm.youtube.createBroadcast(draft)) {
                                        is ApiResult.Success -> {
                                            createdBroadcast = result.value
                                            liveState = LiveState.Live(result.value)
                                        }
                                        is ApiResult.Failure -> createError = result.message
                                    }
                                    creating = false
                                }
                            },
                            onEndBroadcast = {
                                val broadcast = createdBroadcast ?: return@StreamControlsCard
                                ending = true
                                endError = null
                                scope.launch {
                                    when (val result = authVm.youtube.endBroadcast(broadcast.broadcastId)) {
                                        is ApiResult.Success -> {
                                            liveState = LiveState.Idle
                                            createdBroadcast = null
                                        }
                                        is ApiResult.Failure -> endError = result.message
                                    }
                                    ending = false
                                }
                            },
                            onNewStream = onNewLivestream,
                        )
                    }
                    item {
                        QuickActionsCard(
                            liveState = liveState,
                            onToggleMic = { /* TODO */ },
                            onToggleCamera = { /* TODO */ },
                            onToggleScreenCapture = { /* TODO */ },
                        )
                    }
                }
            }
        }

        // Fullscreen preview overlay
        if (showPreviewFullscreen && activeScene != null) {
            FullscreenPreviewOverlay(
                scene = activeScene,
                aspect = settings.preferredAspect,
                onClose = { showPreviewFullscreen = false },
            )
        }

        // Chat overlay
        if (showChat) {
            ChatOverlay(onClose = { showChat = false })
        }

        // End confirmation dialog
        if (ending) {
            EndConfirmationDialog(
                onConfirm = {
                    ending = false
                    // End broadcast logic handled in StreamControlsCard
                },
                onDismiss = { ending = false },
            )
        }
    }
}

// ========================================================================
// Live State
// ========================================================================

sealed interface LiveState {
    data class Live(val broadcast: CreatedBroadcast) : LiveState
    object Idle : LiveState
    data class Connecting(val destination: StreamDestination) : LiveState
    data class Error(val message: String) : LiveState
}

// ========================================================================
// Stream Destination
// ========================================================================

enum class StreamDestination(val label: String, val icon: Glyph) {
    YouTube("YouTube", Glyph.PLAY),
    Twitch("Twitch", Glyph.SIGNAL),
    Custom("Custom RTMP", Glyph.LINK),
}

// ========================================================================
// Stream Health
// ========================================================================

data class StreamHealth(
    val bitrateKbps: Int = 0,
    val fps: Float = 0f,
    val rttMs: Int = 0,
    val droppedFrames: Int = 0,
    val connected: Boolean = false,
)

// ========================================================================
// UI Components
// ========================================================================

@Composable
private fun StudioLiveTopBar(
    liveState: LiveState,
    streamHealth: StreamHealth,
    selectedDestination: StreamDestination,
    onDestinationChange: (StreamDestination) -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = Glyph.CHEVRON_RIGHT,
                modifier = Modifier.size(18.dp).rotate(180f),
                tint = colors.textPrimary,
                strokeWidth = 2.dp,
            )
        }
        Spacer(Modifier.width(8.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = when (liveState) {
                    is LiveState.Live -> "LIVE"
                    is LiveState.Connecting -> "CONNECTING..."
                    is LiveState.Error -> "ERROR"
                    else -> "STANDBY"
                },
                style = VantaDisplay.section,
                color = when (liveState) {
                    is LiveState.Live -> colors.live
                    is LiveState.Connecting -> colors.warning
                    is LiveState.Error -> colors.live
                    else -> colors.textTertiary
                },
            )
            Text(
                text = when (liveState) {
                    is LiveState.Live -> "Streaming to ${selectedDestination.label}"
                    is LiveState.Connecting -> "Connecting to ${selectedDestination.label}..."
                    is LiveState.Error -> liveState.message
                    else -> "Ready to stream"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }

        // Destination selector
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            VantaIcon(
                glyph = selectedDestination.icon,
                modifier = Modifier.size(16.dp),
                tint = colors.textSecondary,
            )
            Text(
                text = selectedDestination.label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )
        }

        // Live indicator
        if (isLive) {
            LiveIndicator()
        }

        Spacer(Modifier.width(4.dp))

        // Settings
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .clickable(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = Glyph.SETTINGS,
                modifier = Modifier.size(20.dp),
                tint = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun LiveIndicator() {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.live)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
            Text(
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LivePreviewCard(
    scene: Scene?,
    liveState: LiveState,
    streamHealth: StreamHealth,
    onFullscreen: () -> Unit,
    aspect: StreamAspect,
) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    com.vanta.live.ui.components.VantaPanel(contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        // Preview header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.vanta.live.ui.components.MiniChip(text = "Program", color = colors.cyan)
                Text(
                    text = scene?.name ?: "No scene",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isLive) {
                    com.vanta.live.ui.components.MiniChip(text = "LIVE", color = colors.live)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VantaIcon(
                    glyph = Glyph.FULLSCREEN,
                    modifier = Modifier.size(20.dp),
                    tint = colors.textSecondary,
                )
                VantaIcon(
                    glyph = Glyph.EDIT,
                    modifier = Modifier.size(20.dp),
                    tint = colors.textSecondary,
                )
            }
        }

        // Preview area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect.widthRatio.toFloat() / aspect.heightRatio.toFloat())
                .background(colors.scenePreview),
            contentAlignment = Alignment.Center,
        ) {
            if (scene != null) {
                SceneStage(
                    scene = scene,
                    aspect = aspect,
                    modifier = Modifier.fillMaxSize(),
                    interactive = false,
                    showHandles = false,
                    chrome = true,
                )
            } else {
                Text(
                    text = "No scene selected",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            // Stream stats overlay when live
            if (isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        StatOverlay("Bitrate", "${streamHealth.bitrateKbps} kbps", colors.cyan)
                        StatOverlay("FPS", streamHealth.fps.toInt().toString(), colors.cyan)
                        StatOverlay("RTT", "${streamHealth.rttMs} ms", colors.cyan)
                        StatOverlay("Dropped", streamHealth.droppedFrames.toString(), 
                            if (streamHealth.droppedFrames > 0) colors.warning else colors.cyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatOverlay(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(text = label, color = color.copy(alpha = 0.7f), fontSize = 8.sp)
    }
}

@Composable
private fun StreamInfoCard(
    broadcast: CreatedBroadcast?,
    liveState: LiveState,
    selectedDestination: StreamDestination,
    onOpenChat: () -> Unit,
) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(text = "Stream Information")

        if (isLive && broadcast != null) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoRow("Title", broadcast.title)
                InfoRow("Platform", selectedDestination.label)
                InfoRow("Privacy", broadcast.rtmpUrl.takeIf { it.contains("youtube") }?.let { "Unlisted" } ?: "Custom")
                InfoRow("Aspect", broadcast.aspect.label)
                if (broadcast.watchUrl != null) {
                    InfoRow("Watch URL", broadcast.watchUrl, onCopy = {
                        copyToClipboard(broadcast.watchUrl!!)
                    }, trailing = {
                        VantaIcon(Glyph.LINK, Modifier.size(16.dp), colors.accent)
                    })
                }

                Spacer(Modifier.height(8.dp))
                com.vanta.live.ui.components.VantaButton(
                    text = "Open Chat",
                    onClick = onOpenChat,
                    glyph = Glyph.SIGNAL,
                    primary = false,
                )
            }
        } else {
            Text(
                text = "Create a broadcast to see stream information",
                color = colors.textTertiary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, onCopy: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val colors = Vanta.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(text = label.uppercase(), style = VantaDisplay.section, color = colors.textTertiary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = value,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onCopy != null) {
                VantaIcon(Glyph.LINK, Modifier.size(18.dp), colors.accent)
                    .let { it }
                // Clickable copy area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceElevated)
                        .clickable(onClick = onCopy),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    trailing?.invoke()
                }
            }
        }
    }
}

@Composable
private fun AudioMixerLiveCard(
    project: StudioProject,
    liveState: LiveState,
    streamHealth: StreamHealth,
) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(
            text = "Audio Mixer",
            trailing = {
                com.vanta.live.ui.components.MiniChip(
                    text = if (isLive) "Live" else "Monitor",
                    color = if (isLive) colors.success else colors.textTertiary,
                )
            },
        )

        // Microphone level
        AudioMeterCard(
            label = "Microphone",
            level = if (isLive) (0.3f..0.8f).random() else 0.1f,
            color = colors.cyan,
        )

        // System audio level
        if (project.settings.audioSource.name == "INTERNAL") {
            AudioMeterCard(
                label = "System Audio",
                level = if (isLive) (0.2f..0.6f).random() else 0.05f,
                color = colors.accent,
            )
        }

        // Master output
        AudioMeterCard(
            label = "Master Output",
            level = if (isLive) (0.4f..0.9f).random() else 0.15f,
            color = colors.live,
        )

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.vanta.live.ui.components.VantaButton(
                text = if (isLive) "Mute All" : "Unmute All",
                onClick = { /* TODO */ },
                glyph = Glyph.MIC_OFF,
                primary = isLive,
            )
            com.vanta.live.ui.components.VantaButton(
                text = "Audio Settings",
                onClick = { /* TODO */ },
                glyph = Glyph.SETTINGS,
                primary = false,
            )
        }
    }
}

@Composable
private fun AudioMeterCard(label: String, level: Float, color: Color) {
    val colors = Vanta.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = label, color = colors.textPrimary, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Text(text = "${(level * 100).roundToInt()}%", color = colors.textSecondary, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.height(4.dp))
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceElevated),
        ) {
            val barWidth = (size.width * level).coerceAtLeast(4.dp.toPx())
            drawRect(
                color = color,
                topLeft = Offset.Zero,
                size = android.graphics.Size(barWidth.roundToInt(), size.height.roundToInt()),
            )
        }
    }
}

@Composable
private fun SceneSelectorLiveCard(
    project: StudioProject,
    activeSceneId: String?,
    onSelectScene: (String) -> Unit,
) {
    val colors = Vanta.colors

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(text = "Scenes")

        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.foundation.lazy.items(project.scenes, key = { it.id }) { scene ->
                val isActive = scene.id == activeSceneId
                Column(
                    modifier = Modifier
                        .width(100.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isActive) colors.accent.copy(alpha = 0.16f) else colors.surface)
                        .border(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) colors.accent else colors.border,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable(onClick = { onSelectScene(scene.id) })
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SceneStage(
                        scene = scene,
                        aspect = StreamAspect.LANDSCAPE,
                        maxHeight = 56.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = scene.name,
                        color = if (isActive) colors.accent else colors.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${scene.sources.count { !it.type.isCanvas }} layers",
                        color = colors.textTertiary,
                        fontSize = 8.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(streamHealth: StreamHealth, liveState: LiveState, selectedDestination: StreamDestination) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(text = "Connection Status")

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Connection indicator
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (streamHealth.connected && isLive) colors.success else colors.textTertiary),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (isLive) "Connected" else "Disconnected",
                    color = if (isLive) colors.success else colors.textSecondary,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = if (isLive) "Streaming to ${selectedDestination?.label ?: "platform"}" else "Ready to connect",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (isLive) {
                com.vanta.live.ui.components.MiniChip(text = "LIVE", color = colors.live)
            }
        }

        if (isLive) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConnectionStat("Uptime", formatUptime(System.currentTimeMillis()), colors.cyan)
                ConnectionStat("Bitrate", "${streamHealth.bitrateKbps} kbps", colors.cyan)
                ConnectionStat("RTT", "${streamHealth.rttMs} ms", colors.cyan)
                ConnectionStat("Health", "${(100 - streamHealth.droppedFrames * 2).coerceAtLeast(0)}%", 
                    if (streamHealth.droppedFrames > 5) colors.warning else colors.success)
            }
        }
    }
}

@Composable
private fun ConnectionStat(label: String, value: String, color: Color) {
    val colors = Vanta.colors
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, color = color, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(text = label, color = colors.textTertiary, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun StreamQualityCard(streamHealth: StreamHealth, settings: com.vanta.live.data.AppSettings) {
    val colors = Vanta.colors

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(text = "Stream Quality")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QualityPresetChip(
                label = "1080p30",
                selected = settings.preferredVideoHeight == 1080 && settings.preferredFrameRate == 30,
                onClick = { /* TODO */ },
            )
            QualityPresetChip(
                label = "720p60",
                selected = settings.preferredVideoHeight == 720 && settings.preferredFrameRate == 60,
                onClick = { /* TODO */ },
            )
            QualityPresetChip(
                label = "720p30",
                selected = settings.preferredVideoHeight == 720 && settings.preferredFrameRate == 30,
                onClick = { /* TODO */ },
            )
            QualityPresetChip(
                label = "480p30",
                selected = settings.preferredVideoHeight == 480 && settings.preferredFrameRate == 30,
                onClick = { /* TODO */ },
            )
        }

        Spacer(Modifier.height(8.dp))
        com.vanta.live.ui.components.SettingsNote(
            "Quality presets are targets. Actual output depends on device encoder capabilities and network conditions."
        )
    }
}

@Composable
private fun QualityPresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.surface)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.accent else colors.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun StreamControlsCard(
    liveState: LiveState,
    creating: Boolean,
    createError: String?,
    ending: Boolean,
    endError: String?,
    onCreateBroadcast: () -> Unit,
    onEndBroadcast: () -> Unit,
    onNewStream: () -> Unit,
) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(text = "Broadcast Controls")

        if (isLive) {
            // Live state - show end button and status
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(colors.live),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "LIVE ON AIR",
                        color = colors.live,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (ending) {
                    CircularProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        color = colors.live,
                        strokeWidth = 3.dp,
                    )
                    Text("Ending broadcast...", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }

                if (endError != null) {
                    Text(text = endError, color = colors.live, style = MaterialTheme.typography.bodySmall)
                }

                com.vanta.live.ui.components.VantaButton(
                    text = if (ending) "Ending..." else "End Broadcast",
                    onClick = onEndBroadcast,
                    enabled = !ending,
                    destructive = true,
                    glyph = Glyph.STOP,
                )

                com.vanta.live.ui.components.VantaButton(
                    text = "New Stream",
                    onClick = onNewStream,
                    glyph = Glyph.ADD,
                    primary = false,
                )
            }
        } else {
            // Idle state - show create/start button
            if (creating) {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    color = colors.accent,
                    strokeWidth = 3.dp,
                )
                Text("Creating broadcast...", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }

            if (createError != null) {
                Text(text = createError, color = colors.live, style = MaterialTheme.typography.bodySmall)
            }

            com.vanta.live.ui.components.GradientActionButton(
                text = "Go Live",
                onClick = onCreateBroadcast,
                glyph = Glyph.SIGNAL,
                enabled = !creating,
            )

            Spacer(Modifier.height(8.dp))
            com.vanta.live.ui.components.VantaButton(
                text = "New Stream Setup",
                onClick = onNewStream,
                glyph = Glyph.ADD,
                primary = false,
            )
        }
    }
}

@Composable
private fun QuickActionsCard(
    liveState: LiveState,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleScreenCapture: () -> Unit,
) {
    val colors = Vanta.colors
    val isLive = liveState is LiveState.Live

    com.vanta.live.ui.components.VantaPanel {
        com.vanta.live.ui.components.SectionLabel(text = "Quick Actions")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickActionButton(
                label = "Mic",
                glyph = Glyph.MIC,
                active = isLive,
                color = colors.cyan,
                onClick = onToggleMic,
            )
            QuickActionButton(
                label = "Camera",
                glyph = Glyph.CAMERA,
                active = false,
                color = colors.accent,
                onClick = onToggleCamera,
            )
            QuickActionButton(
                label = "Screen",
                glyph = Glyph.SCREEN,
                active = isLive,
                color = colors.warning,
                onClick = onToggleScreenCapture,
            )
            QuickActionButton(
                label = "Chat",
                glyph = Glyph.SIGNAL,
                active = false,
                color = colors.accent,
                onClick = { /* TODO */ },
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    glyph: Glyph,
    active: Boolean,
    color: Color,
    onClick: () -> Unit,
) {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) color.copy(alpha = 0.14f) else colors.surface)
            .border(
                width = 1.dp,
                color = if (active) color else colors.border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VantaIcon(
                glyph = glyph,
                modifier = Modifier.size(24.dp),
                tint = if (active) color else colors.textSecondary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) color else colors.textSecondary,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun FullscreenPreviewOverlay(
    scene: Scene,
    aspect: StreamAspect,
    onClose: () -> Unit,
) {
    val colors = Vanta.colors
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            SceneStage(
                scene = scene,
                aspect = aspect,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            VantaIcon(
                glyph = Glyph.CLOSE,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onClose),
                tint = Color.White,
                strokeWidth = 2.5.dp,
            )
        }
    }
}

@Composable
private fun ChatOverlay(onClose: () -> Unit) {
    val colors = Vanta.colors
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = "Live Chat", color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                    VantaIcon(
                        glyph = Glyph.CLOSE,
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.surface).clickable(onClick = onClose),
                        tint = colors.textPrimary,
                    )
                }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    androidx.compose.foundation.lazy.items(10) { index ->
                        ChatMessage(
                            username = "Viewer${index + 1}",
                            message = "This is a sample chat message #${index + 1}",
                            isHighlighted = index % 3 == 0,
                        )
                    }
                }
                // Chat input
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = "",
                        onValueChange = {},
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Type a message...", color = colors.textTertiary) },
                        singleLine = true,
                    )
                    Spacer(Modifier.width(8.dp))
                    VantaIcon(
                        glyph = Glyph.SIGNAL,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(onClick = { /* TODO */ }),
                        tint = colors.onAccent,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessage(username: String, message: String, isHighlighted: Boolean) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isHighlighted) colors.accent.copy(alpha = 0.1f) else colors.surface)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = username.take(1).uppercase(), color = colors.accent, fontWeight = FontWeight.Bold)
        }
        Column {
            Text(text = username, color = colors.textPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(text = message, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EndConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = Vanta.colors
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text("End Broadcast?") },
        text = { Text("This will stop the live stream and transition the broadcast to complete on YouTube.") },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { onConfirm(); onDismiss() },
            ) { Text("End Stream", color = colors.live, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}

// ========================================================================
// Helpers
// ========================================================================

private fun copyToClipboard(text: String) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    clipboard.setText(AnnotatedString(text))
}

private fun formatUptime(startMs: Long): String {
    val elapsed = (System.currentTimeMillis() - startMs) / 1000
    val hours = elapsed / 3600
    val minutes = (elapsed % 3600) / 60
    val seconds = elapsed % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}