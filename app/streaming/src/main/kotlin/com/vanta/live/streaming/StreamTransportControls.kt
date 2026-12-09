package com.vanta.live.streaming

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.recording.RecordingPhase
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.StatPill
import com.vanta.live.ui.components.StatusPill
import com.vanta.live.ui.components.ToolButton
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText
import com.vanta.live.ui.theme.VantaWarning
import kotlinx.coroutines.flow.StateFlow

/**
 * Streaming transport controls for the Studio header.
 *
 * Shows: Go Live button (with streaming state), health pills, quick settings.
 * Replaces the "Go Live" GradientActionButton in TransportCard when streaming is active.
 */
@Composable
fun StreamTransportControls(
    vm: StreamViewModel,
    onOpenStreamSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    var showQuickSettings by remember { mutableStateOf(false) }

    VantaPanel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Primary row: Go Live button + health pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Go Live / Live button
                StreamActionButton(
                    uiState = uiState,
                    onClick = {
                        when (uiState.streamPhase) {
                            StreamPhase.IDLE -> {
                                if (uiState.canStartStream) {
                                    // Signal to parent to request screen capture
                                    // The actual start is handled by StudioScreen via VantaApp
                                }
                            }
                            StreamPhase.STREAMING, StreamPhase.RECONNECTING -> {
                                vm.stopStreaming()
                            }
                            StreamPhase.CONNECTING -> {
                                // Could cancel connection
                            }
                            StreamPhase.ERROR -> {
                                vm.dismissStreamError()
                            }
                        }
                    },
                    onLongClick = { showQuickSettings = !showQuickSettings },
                )

                // Health pills (only when streaming)
                if (uiState.streamPhase == StreamPhase.STREAMING || uiState.streamPhase == StreamPhase.RECONNECTING) {
                    StreamHealthPills(uiState = uiState)
                }

                // Quick settings button
                VantaIconButton(
                    glyph = Glyph.SETTINGS,
                    contentDescription = "Stream settings",
                    onClick = onOpenStreamSettings,
                    size = 40.dp,
                )
            }

            // Quick settings panel (expandable)
            if (showQuickSettings) {
                StreamQuickSettings(
                    vm = vm,
                    uiState = uiState,
                    onDismiss = { showQuickSettings = false },
                )
            }
        }
    }
}

/**
 * Primary action button: Go Live / Live / Stop / Reconnecting.
 */
@Composable
private fun StreamActionButton(
    uiState: StreamUiState,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isStreaming = uiState.streamPhase == StreamPhase.STREAMING
    val isConnecting = uiState.streamPhase == StreamPhase.CONNECTING || uiState.streamPhase == StreamPhase.RECONNECTING
    val isError = uiState.streamPhase == StreamPhase.ERROR

    val bgBrush = when {
        isStreaming -> Brush.radialGradient(listOf(Color(0xFFE53935), Color(0xFFB71C1C)))
        isError -> Brush.linearGradient(listOf(Color(0xFFE53935), Color(0xFFB71C1C)))
        isConnecting -> Brush.linearGradient(listOf(Color(0xFF00D4FF), Color(0xFF0099CC)))
        uiState.isConfigured -> Brush.linearGradient(listOf(Color(0xFF00E5A0), Color(0xFF00B886)))
        else -> Brush.linearGradient(listOf(Color(0xFF6B5BFF), Color(0xFF5544DD)))
    }

    val textColor = Color.White
    val iconTint = Color.White

    Box(
        modifier = modifier
            .height(48.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush)
            .clickable(onClick = onClick)
            .then(onLongClick?.let { modifier.combinedClickable(onLongClick = it) } ?: modifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            // Live indicator / spinner
            when {
                isStreaming -> {
                    LiveIndicator(
                        modifier = Modifier.padding(end = 8.dp),
                        isPulsing = true,
                    )
                }
                isConnecting -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp).padding(end = 8.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                }
                isError -> {
                    VantaIcon(Glyph.ERROR, Modifier.size(18.dp).padding(end = 8.dp), Color.White)
                }
                else -> {
                    VantaIcon(Glyph.SIGNAL, Modifier.size(18.dp).padding(end = 8.dp), iconTint)
                }
            }

            // Button text
            Text(
                text = uiState.primaryText,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )

            // Key shortcut hint (when not streaming)
            if (uiState.streamPhase == StreamPhase.IDLE && uiState.isConfigured) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Long-press: quick settings",
                    color = textColor.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

/**
 * Pulsing "LIVE" indicator.
 */
@Composable
private fun LiveIndicator(
    modifier: Modifier = Modifier,
    isPulsing: Boolean = true,
) {
    val alpha = if (isPulsing) {
        // Simple pulsing via remember with key - in real app use Animatable
        (System.currentTimeMillis() / 500 % 2).let { if (it == 0) 1f else 0.4f }
    } else 1f

    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = alpha)),
    )
}

/**
 * Health metric pills shown during streaming.
 */
@Composable
private fun StreamHealthPills(
    uiState: StreamUiState,
    modifier: Modifier = Modifier,
) {
    val health = uiState.streamHealth
    if (health == null) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Bitrate
        StatPill(
            label = "Bitrate",
            value = "${health.videoBitrateKbps} kbps",
            accent = VantaCyan,
        )

        // FPS
        StatPill(
            label = "FPS",
            value = "${health.fps}",
            accent = if (health.fps >= 25) VantaCyan else VantaWarning,
        )

        // Dropped frames (only if > 0)
        if (health.droppedFrames > 0) {
            StatPill(
                label = "Dropped",
                value = health.droppedFrames.toString(),
                accent = VantaWarning,
            )
        }

        // RTT
        if (health.rttMs > 0) {
            StatPill(
                label = "RTT",
                value = "${health.rttMs}ms",
                accent = when {
                    health.rttMs < 100 -> VantaCyan
                    health.rttMs < 300 -> VantaWarning
                    else -> VantaLive
                },
            )
        }

        // Buffer health
        StatPill(
            label = "Buffer",
            value = "${(health.bufferHealth * 100).toInt()}%",
            accent = when {
                health.bufferHealth > 0.5 -> VantaCyan
                health.bufferHealth > 0.2 -> VantaWarning
                else -> VantaLive
            },
        )
    }
}

/**
 * Expandable quick settings panel.
 */
@Composable
private fun StreamQuickSettings(
    vm: StreamViewModel,
    uiState: StreamUiState,
    onDismiss: () -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        elevation = 2.dp,
        backgroundColor = VantaSurfaceElevated,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Quick Stream Settings",
                    color = VantaText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                VantaIconButton(
                    glyph = Glyph.CLOSE,
                    contentDescription = "Close quick settings",
                    onClick = onDismiss,
                    size = 32.dp,
                )
            }

            // Profile selector
            StreamProfileSelector(
                currentProfile = uiState.activeProfile,
                profiles = vm.profiles,
                onSelect = { profile -> vm.setActiveProfile(profile); onDismiss() },
            )

            // Stream key (for current profile)
            if (uiState.activeProfile.id.startsWith("custom_") || uiState.streamKey.isNotBlank()) {
                StreamKeyInput(
                    currentKey = uiState.streamKey,
                    hint = uiState.activeProfile.streamKeyHint,
                    onChange = { key -> vm.setStreamKey(key) },
                )
            }

            // Custom server URL (for custom profiles)
            if (uiState.activeProfile.id.startsWith("custom_")) {
                StreamServerUrlInput(
                    currentUrl = vm.streamSettings.value.customServerUrl,
                    onChange = { url -> vm.setCustomServerUrl(url) },
                )
            }

            // Bitrate override
            BitrateOverrideRow(
                currentBitrate = vm.streamSettings.value.videoBitrateKbps,
                defaultBitrate = uiState.activeProfile.defaultVideoBitrateKbps,
                onChange = { kbps -> vm.setVideoBitrate(kbps) },
            )

            // Resolution override
            ResolutionOverrideRow(
                currentWidth = vm.streamSettings.value.width,
                currentHeight = vm.streamSettings.value.height,
                defaultWidth = uiState.activeProfile.defaultWidth,
                defaultHeight = uiState.activeProfile.defaultHeight,
                onChange = { w, h -> vm.setResolution(w, h) },
            )

            // FPS override
            FpsOverrideRow(
                currentFps = vm.streamSettings.value.fps,
                defaultFps = uiState.activeProfile.defaultFps,
                onChange = { fps -> vm.setFps(fps) },
            )

            // Audio bitrate
            AudioBitrateOverrideRow(
                currentBitrate = vm.streamSettings.value.audioBitrateKbps,
                defaultBitrate = uiState.activeProfile.defaultAudioBitrateKbps,
                onChange = { kbps -> vm.setAudioBitrate(kbps) },
            )

            // Hardware acceleration toggle
            HardwareAccelToggle(
                enabled = vm.streamSettings.value.hardwareAcceleration,
                onChange = { enabled -> vm.setHardwareAcceleration(enabled) },
            )

            // Mute toggle (when streaming)
            if (uiState.streamPhase == StreamPhase.STREAMING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Mute Stream Audio", color = VantaText, fontSize = 12.sp)
                    VantaIconButton(
                        glyph = if (uiState.isMuted) Glyph.MIC_OFF else Glyph.MIC,
                        contentDescription = if (uiState.isMuted) "Unmute" else "Mute",
                        onClick = { vm.toggleStreamMute() },
                        active = !uiState.isMuted,
                        tint = if (uiState.isMuted) VantaLive else VantaCyan,
                    )
                }
            }
        }
    }
}

/**
 * Profile selector dropdown.
 */
@Composable
private fun StreamProfileSelector(
    currentProfile: StreamProfile,
    profiles: List<StreamProfile>,
    onSelect: (StreamProfile) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Platform", color = VantaMuted, fontSize = 10.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                profiles.forEach { profile ->
                    val isSelected = profile.id == currentProfile.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) VantaPurple.copy(alpha = 0.2f) else VantaSurface)
                            .border(1.dp, if (isSelected) VantaPurple else VantaBorder, RoundedCornerShape(8.dp))
                            .clickable { onSelect(profile) }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        VantaIcon(
                            glyph = Glyph.valueOf(profile.glyph),
                            modifier = Modifier.size(20.dp),
                            tint = if (isSelected) VantaCyan else VantaMuted,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = profile.name,
                            color = if (isSelected) VantaText else VantaMuted,
                            fontSize = 9.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Stream key input field.
 */
@Composable
private fun StreamKeyInput(
    currentKey: String,
    hint: String,
    onChange: (String) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Stream Key", color = VantaMuted, fontSize = 10.sp)
            androidx.compose.material3.TextField(
                modifier = Modifier.fillMaxWidth(),
                value = currentKey,
                onValueChange = onChange,
                label = { Text(hint, color = VantaFaint, fontSize = 11.sp) },
                singleLine = true,
                visualTransformation = androidx.compose.foundation.text.PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                ),
                colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
                    containerColor = VantaSurfaceElevated,
                    focusedIndicatorColor = VantaCyan,
                    unfocusedIndicatorColor = VantaBorder,
                    disabledIndicatorColor = VantaBorder.copy(alpha = 0.5f),
                    textColor = VantaText,
                    placeholderColor = VantaFaint,
                    labelColor = VantaMuted,
                ),
            )
        }
    }
}

/**
 * Custom server URL input.
 */
@Composable
private fun StreamServerUrlInput(
    currentUrl: String,
    onChange: (String) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Server URL", color = VantaMuted, fontSize = 10.sp)
            androidx.compose.material3.TextField(
                modifier = Modifier.fillMaxWidth(),
                value = currentUrl,
                onValueChange = onChange,
                label = { Text("rtmp://your-server.com/app", color = VantaFaint, fontSize = 11.sp) },
                singleLine = true,
                keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Url,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                ),
                colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
                    containerColor = VantaSurfaceElevated,
                    focusedIndicatorColor = VantaCyan,
                    unfocusedIndicatorColor = VantaBorder,
                    disabledIndicatorColor = VantaBorder.copy(alpha = 0.5f),
                    textColor = VantaText,
                    placeholderColor = VantaFaint,
                    labelColor = VantaMuted,
                ),
            )
        }
    }
}

/**
 * Bitrate override row.
 */
@Composable
private fun BitrateOverrideRow(
    currentBitrate: Int,
    defaultBitrate: Int,
    onChange: (Int) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Video Bitrate", color = VantaMuted, fontSize = 10.sp)
                Text(
                    text = if (currentBitrate > 0) "${currentBitrate} kbps" else "${defaultBitrate} kbps (default)",
                    color = if (currentBitrate > 0) VantaText else VantaFaint,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            androidx.compose.material3.Slider(
                modifier = Modifier.fillMaxWidth(),
                value = (if (currentBitrate > 0) currentBitrate else defaultBitrate).toFloat(),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = 500f..20000f,
                steps = (20000 - 500) / 500,
                enabled = true,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = VantaCyan,
                    trackColor = VantaCyan,
                    inactiveTrackColor = VantaBorder,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("500", color = VantaFaint, fontSize = 8.sp)
                Text("20000", color = VantaFaint, fontSize = 8.sp)
            }
            if (currentBitrate > 0) {
                VantaButton(
                    text = "Reset to default",
                    onClick = { onChange(0) },
                    primary = false,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.End),
                )
            }
        }
    }
}

/**
 * Resolution override row.
 */
@Composable
private fun ResolutionOverrideRow(
    currentWidth: Int,
    currentHeight: Int,
    defaultWidth: Int,
    defaultHeight: Int,
    onChange: (Int, Int) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Resolution", color = VantaMuted, fontSize = 10.sp)
                Text(
                    text = if (currentWidth > 0 && currentHeight > 0) "${currentWidth}×${currentHeight}" else "${defaultWidth}×${defaultHeight} (default)",
                    color = if (currentWidth > 0) VantaText else VantaFaint,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                androidx.compose.material3.TextField(
                    modifier = Modifier.weight(1f).width(0.dp),
                    value = if (currentWidth > 0) currentWidth.toString() else "",
                    onValueChange = { s -> s.toIntOrNull()?.let { onChange(it, if (currentHeight > 0) currentHeight else defaultHeight) } },
                    label = { Text("Width", color = VantaFaint, fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
                        containerColor = VantaSurfaceElevated,
                        focusedIndicatorColor = VantaCyan,
                        unfocusedIndicatorColor = VantaBorder,
                        textColor = VantaText,
                        placeholderColor = VantaFaint,
                        labelColor = VantaMuted,
                    ),
                )
                Text("×", color = VantaMuted, fontSize = 14.sp)
                androidx.compose.material3.TextField(
                    modifier = Modifier.weight(1f).width(0.dp),
                    value = if (currentHeight > 0) currentHeight.toString() else "",
                    onValueChange = { s -> s.toIntOrNull()?.let { onChange(if (currentWidth > 0) currentWidth else defaultWidth, it) } },
                    label = { Text("Height", color = VantaFaint, fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
                        containerColor = VantaSurfaceElevated,
                        focusedIndicatorColor = VantaCyan,
                        unfocusedIndicatorColor = VantaBorder,
                        textColor = VantaText,
                        placeholderColor = VantaFaint,
                        labelColor = VantaMuted,
                    ),
                )
            }
            if (currentWidth > 0 || currentHeight > 0) {
                VantaButton(
                    text = "Reset to default",
                    onClick = { onChange(0, 0) },
                    primary = false,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.End),
                )
            }
        }
    }
}

/**
 * FPS override row.
 */
@Composable
private fun FpsOverrideRow(
    currentFps: Int,
    defaultFps: Int,
    onChange: (Int) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Frame Rate", color = VantaMuted, fontSize = 10.sp)
                Text(
                    text = if (currentFps > 0) "${currentFps} fps" else "${defaultFps} fps (default)",
                    color = if (currentFps > 0) VantaText else VantaFaint,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 24, 30, 60).forEach { fps ->
                    val isSelected = (if (currentFps > 0) currentFps else defaultFps) == fps
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) VantaPurple.copy(alpha = 0.2f) else VantaSurface)
                            .border(1.dp, if (isSelected) VantaPurple else VantaBorder, RoundedCornerShape(8.dp))
                            .clickable { onChange(fps) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("$fps", color = if (isSelected) VantaText else VantaMuted, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        Text("fps", color = VantaFaint, fontSize = 8.sp)
                    }
                }
            }
            if (currentFps > 0) {
                VantaButton(
                    text = "Reset to default",
                    onClick = { onChange(0) },
                    primary = false,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.End),
                )
            }
        }
    }
}

/**
 * Audio bitrate override row.
 */
@Composable
private fun AudioBitrateOverrideRow(
    currentBitrate: Int,
    defaultBitrate: Int,
    onChange: (Int) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Audio Bitrate", color = VantaMuted, fontSize = 10.sp)
                Text(
                    text = if (currentBitrate > 0) "${currentBitrate} kbps" else "${defaultBitrate} kbps (default)",
                    color = if (currentBitrate > 0) VantaText else VantaFaint,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            androidx.compose.material3.Slider(
                modifier = Modifier.fillMaxWidth(),
                value = (if (currentBitrate > 0) currentBitrate else defaultBitrate).toFloat(),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = 64f..320f,
                steps = (320 - 64) / 32,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = VantaCyan,
                    trackColor = VantaCyan,
                    inactiveTrackColor = VantaBorder,
                ),
            )
            if (currentBitrate > 0) {
                VantaButton(
                    text = "Reset to default",
                    onClick = { onChange(0) },
                    primary = false,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.End),
                )
            }
        }
    }
}

/**
 * Hardware acceleration toggle.
 */
@Composable
private fun HardwareAccelToggle(
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    VantaPanel(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = VantaSurface,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Hardware Acceleration", color = VantaText, fontSize = 12.sp)
                Text("Use hardware encoder (lower CPU, may have compatibility issues)", color = VantaFaint, fontSize = 9.sp)
            }
            androidx.compose.material3.Switch(
                checked = enabled,
                onCheckedChange = onChange,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    thumbColor = enabled ? VantaCyan : VantaMuted,
                    trackColor = enabled ? VantaCyan.copy(alpha = 0.5f) : VantaBorder,
                ),
            )
        }
    }
}