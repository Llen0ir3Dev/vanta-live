package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.streaming.StreamPhase
import com.vanta.live.streaming.StreamSettings
import com.vanta.live.streaming.StreamState
import com.vanta.live.streaming.StreamViewModel
import com.vanta.live.streaming.StreamProfiles
import com.vanta.live.streaming.StreamTransportControls
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.StatPill
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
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

@Composable
fun StreamScreen(
    vm: StudioViewModel,
    streamVm: StreamViewModel,
    onGoToStudio: () -> Unit,
) {
    val streamState by streamVm.streamState.collectAsStateWithLifecycle()
    val streamSettings by streamVm.streamSettings.collectAsStateWithLifecycle()
    val activeProfile by streamVm.activeProfile.collectAsStateWithLifecycle()
    val uiState by streamVm.uiState.collectAsStateWithLifecycle()

    var showAddProfile by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A18)),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 8.dp,
                bottom = 100.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Streaming status header
            item {
                StreamStatusHeader(
                    streamState = streamState,
                    activeProfile = activeProfile,
                    onGoToStudio = onGoToStudio,
                )
            }

            // Transport controls (Go Live button + health pills)
            item {
                StreamTransportControls(
                    vm = streamVm,
                    onOpenStreamSettings = { /* Already in stream tab */ },
                )
            }

            // Platform profiles
            item {
                StreamProfilesSection(
                    vm = streamVm,
                    activeProfile = activeProfile,
                    profiles = streamVm.profiles,
                )
            }

            // Stream key input
            item {
                StreamKeySection(
                    streamSettings = streamSettings,
                    activeProfile = activeProfile,
                    onKeyChange = { key -> streamVm.setStreamKey(key) },
                )
            }

            // Custom server URL (for custom profiles)
            if (activeProfile.id.startsWith("custom_")) {
                item {
                    CustomServerUrlSection(
                        streamSettings = streamSettings,
                        onUrlChange = { url -> streamVm.setCustomServerUrl(url) },
                    )
                }
            }

            // Advanced overrides
            item {
                StreamOverridesSection(
                    streamVm = streamVm,
                    streamSettings = streamSettings,
                    activeProfile = activeProfile,
                )
            }

            // Connection test
            item {
                StreamTestSection(
                    streamVm = streamVm,
                    streamState = streamState,
                )
            }
        }
    }
}

@Composable
private fun StreamStatusHeader(
    streamState: StreamState,
    activeProfile: com.vanta.live.streaming.StreamProfile,
    onGoToStudio: () -> Unit,
) {
    VantaPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Stream Status", color = VantaText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Configure and go live to ${activeProfile.name}", color = VantaMuted, fontSize = 11.sp)
                }
                VantaButton(
                    text = "Studio",
                    onClick = onGoToStudio,
                    primary = false,
                )
            }

            // Status pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(
                    text = when (streamState.phase) {
                        StreamPhase.IDLE -> "Standby"
                        StreamPhase.CONNECTING -> "Connecting"
                        StreamPhase.STREAMING -> "LIVE"
                        StreamPhase.RECONNECTING -> "Reconnecting"
                        StreamPhase.ERROR -> "Error"
                    },
                    color = when (streamState.phase) {
                        StreamPhase.IDLE -> VantaCyan
                        StreamPhase.CONNECTING, StreamPhase.RECONNECTING -> VantaWarning
                        StreamPhase.STREAMING -> VantaLive
                        StreamPhase.ERROR -> VantaLive
                    },
                )

                StatPill(label = "Platform", value = activeProfile.name, accent = VantaPurple)

                if (streamState.phase == StreamPhase.STREAMING || streamState.phase == StreamPhase.RECONNECTING) {
                    streamState.health?.let { health ->
                        StatPill(label = "Bitrate", value = "${health.videoBitrateKbps} kbps", accent = VantaCyan)
                        StatPill(label = "FPS", value = "${health.fps}", accent = if (health.fps >= 25) VantaCyan else VantaWarning)
                        if (health.rttMs > 0) {
                            StatPill(label = "RTT", value = "${health.rttMs}ms", accent = when {
                                health.rttMs < 100 -> VantaCyan
                                health.rttMs < 300 -> VantaWarning
                                else -> VantaLive
                            })
                        }
                    }
                }
            }

            if (streamState.error != null) {
                Text(
                    text = "Error: ${streamState.error}",
                    color = VantaLive,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun StreamProfilesSection(
    vm: StreamViewModel,
    activeProfile: com.vanta.live.streaming.StreamProfile,
    profiles: List<com.vanta.live.streaming.StreamProfile>,
) {
    VantaPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(text = "Platform")

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(profiles) { profile ->
                    val isSelected = profile.id == activeProfile.id
                    Column(
                        modifier = Modifier
                            .width(90.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) VantaPurple.copy(alpha = 0.2f) else VantaSurface)
                            .border(1.5.dp, if (isSelected) VantaPurple else VantaBorder, RoundedCornerShape(12.dp))
                            .clickable { vm.setActiveProfile(profile) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        VantaIcon(
                            glyph = Glyph.valueOf(profile.glyph),
                            modifier = Modifier.size(28.dp),
                            tint = if (isSelected) VantaCyan else VantaMuted,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = profile.name,
                            color = if (isSelected) VantaText else VantaMuted,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Text(
                            text = if (profile.isRtmp) "RTMP" else "SRT",
                            color = VantaFaint,
                            fontSize = 8.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamKeySection(
    streamSettings: StreamSettings,
    activeProfile: com.vanta.live.streaming.StreamProfile,
    onKeyChange: (String) -> Unit,
) {
    VantaPanel {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(text = "Stream Key")
            androidx.compose.material3.TextField(
                modifier = Modifier.fillMaxWidth(),
                value = streamSettings.streamKey,
                onValueChange = onKeyChange,
                label = { Text(activeProfile.streamKeyHint, color = VantaFaint, fontSize = 11.sp) },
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
            Text(
                text = "Get your stream key from ${activeProfile.name}'s dashboard.",
                color = VantaFaint,
                fontSize = 9.sp,
            )
        }
    }
}

@Composable
private fun CustomServerUrlSection(
    streamSettings: StreamSettings,
    onUrlChange: (String) -> Unit,
) {
    VantaPanel {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(text = "Custom Server URL")
            androidx.compose.material3.TextField(
                modifier = Modifier.fillMaxWidth(),
                value = streamSettings.customServerUrl,
                onValueChange = onUrlChange,
                label = { Text("rtmp://your-server.com/app or srt://your-server.com:9000", color = VantaFaint, fontSize = 11.sp) },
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

@Composable
private fun StreamOverridesSection(
    streamVm: StreamViewModel,
    streamSettings: StreamSettings,
    activeProfile: com.vanta.live.streaming.StreamProfile,
) {
    VantaPanel {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel(text = "Quality Overrides (Optional)")
            Text(
                text = "Leave blank to use ${activeProfile.name} defaults.",
                color = VantaFaint,
                fontSize = 9.sp,
            )

            // Bitrate override
            OverrideSlider(
                label = "Video Bitrate",
                current = streamSettings.videoBitrateKbps,
                default = activeProfile.defaultVideoBitrateKbps,
                min = 500,
                max = 20000,
                step = 500,
                unit = "kbps",
                onChange = { streamVm.setVideoBitrate(it) },
            )

            // Resolution override
            OverrideResolution(
                currentWidth = streamSettings.width,
                currentHeight = streamSettings.height,
                defaultWidth = activeProfile.defaultWidth,
                defaultHeight = activeProfile.defaultHeight,
                onChange = { w, h -> streamVm.setResolution(w, h) },
            )

            // FPS override
            OverrideFps(
                current = streamSettings.fps,
                default = activeProfile.defaultFps,
                onChange = { streamVm.setFps(it) },
            )

            // Audio bitrate override
            OverrideSlider(
                label = "Audio Bitrate",
                current = streamSettings.audioBitrateKbps,
                default = activeProfile.defaultAudioBitrateKbps,
                min = 64,
                max = 320,
                step = 32,
                unit = "kbps",
                onChange = { streamVm.setAudioBitrate(it) },
            )

            // Hardware acceleration
            OverrideToggle(
                label = "Hardware Acceleration",
                description = "Use hardware encoder (lower CPU, may have compatibility issues)",
                enabled = streamSettings.hardwareAcceleration,
                onChange = { streamVm.setHardwareAcceleration(it) },
            )
        }
    }
}

@Composable
private fun OverrideSlider(
    label: String,
    current: Int,
    default: Int,
    min: Int,
    max: Int,
    step: Int,
    unit: String,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = VantaMuted, fontSize = 10.sp)
            Text(
                text = if (current > 0) "$current $unit" else "$default $unit (default)",
                color = if (current > 0) VantaText else VantaFaint,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        androidx.compose.material3.Slider(
            modifier = Modifier.fillMaxWidth(),
            value = (if (current > 0) current else default).toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min) / step,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = VantaCyan,
                trackColor = VantaCyan,
                inactiveTrackColor = VantaBorder,
            ),
        )
        if (current > 0) {
            VantaButton(
                text = "Reset to default",
                onClick = { onChange(0) },
                primary = false,
                modifier = Modifier.align(androidx.compose.ui.Alignment.End),
            )
        }
    }
}

@Composable
private fun OverrideResolution(
    currentWidth: Int,
    currentHeight: Int,
    defaultWidth: Int,
    defaultHeight: Int,
    onChange: (Int, Int) -> Unit,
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

@Composable
private fun OverrideFps(
    current: Int,
    default: Int,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Frame Rate", color = VantaMuted, fontSize = 10.sp)
            Text(
                text = if (current > 0) "$current fps" else "$default fps (default)",
                color = if (current > 0) VantaText else VantaFaint,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(15, 24, 30, 60).forEach { fps ->
                val isSelected = (if (current > 0) current else default) == fps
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
        if (current > 0) {
            VantaButton(
                text = "Reset to default",
                onClick = { onChange(0) },
                primary = false,
                modifier = Modifier.align(androidx.compose.ui.Alignment.End),
            )
        }
    }
}

@Composable
private fun OverrideToggle(
    label: String,
    description: String,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(label, color = VantaText, fontSize = 12.sp)
            Text(description, color = VantaFaint, fontSize = 9.sp)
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

@Composable
private fun StreamTestSection(
    streamVm: StreamViewModel,
    streamState: StreamState,
) {
    VantaPanel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(text = "Connection Test")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VantaButton(
                    text = if (streamState.phase == StreamPhase.CONNECTING) "Testing..." else "Test Connection",
                    onClick = {
                        if (streamState.phase == StreamPhase.IDLE) {
                            // TODO: Implement connection test
                        }
                    },
                    enabled = streamState.phase == StreamPhase.IDLE,
                    modifier = Modifier.weight(1f),
                )

                VantaButton(
                    text = "View Logs",
                    onClick = { /* TODO: Open log viewer */ },
                    primary = false,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "Tests RTMP handshake and bandwidth. Does not go live.",
                color = VantaFaint,
                fontSize = 9.sp,
            )
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}