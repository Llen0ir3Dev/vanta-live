package com.vanta.live.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.BuildConfig
import com.vanta.live.model.AudioSource
import com.vanta.live.model.VideoPreset
import com.vanta.live.ui.components.ChoiceChip
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.InfoNote
import com.vanta.live.ui.components.LabelValue
import com.vanta.live.ui.components.ScreenHeader
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.ToggleRow
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.components.VantaSlider
import com.vanta.live.ui.components.VantaWordmark
import com.vanta.live.ui.theme.VantaBg
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaGradients
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurface
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText
import kotlin.math.roundToInt

private const val GITHUB_URL = "https://github.com/Llen0ir3Dev/vanta-live"

@Composable
fun SettingsScreen(
    vm: StudioViewModel,
    onOpenLicenses: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val project by vm.project.collectAsStateWithLifecycle()
    val settings = project.settings
    val supported = remember(vm.supportedPresets) { vm.supportedPresets.toSet() }
    val uriHandler = LocalUriHandler.current
    val encoderName = remember(vm.encoderReport) {
        vm.encoderReport.lineSequence()
            .firstOrNull { it.startsWith("Video encoder") }
            ?.substringAfter(": ")
            ?: "Unknown encoder"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Settings",
                subtitle = "Capture, audio and performance",
                horizontalPadding = 0.dp,
            )
        }

        item {
            SettingsSection(
                title = "Video",
                subtitle = "Only profiles this device's encoder advertises are enabled.",
            ) {
                LabelValue("Active profile", vm.effectivePreset.label)
                LabelValue("Encoder", encoderName)
                Spacer(Modifier.height(8.dp))
                VideoPreset.values().toList().chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { preset ->
                            PresetTile(
                                preset = preset,
                                selected = preset == vm.effectivePreset,
                                supported = preset in supported,
                                modifier = Modifier.weight(1f),
                                onClick = { vm.setPreset(preset) },
                            )
                        }
                        if (row.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                InfoNote(
                    text = "720p30 is the recommended default for 4 GB phones. Higher profiles are only offered when the hardware H.264 encoder reports support.",
                )
            }
        }

        item {
            SettingsSection(
                title = "Audio",
                subtitle = "Microphone and playback capture",
            ) {
                AudioSource.values().forEach { source ->
                    AudioOptionRow(
                        source = source,
                        selected = source == settings.audioSource,
                        onClick = { vm.setAudioSource(source) },
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (settings.audioSource != AudioSource.NONE) {
                    Spacer(Modifier.height(4.dp))
                    VantaSlider(
                        label = "Input gain",
                        value = settings.micGain,
                        valueRange = 0f..2f,
                        onValueChange = vm::setMicGain,
                        valueLabel = "${(settings.micGain * 100).roundToInt()}%",
                    )
                    Spacer(Modifier.height(4.dp))
                    SectionLabel(text = "AAC bitrate")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(96, 128, 192, 256).forEach { kbps ->
                            Box(Modifier.weight(1f)) {
                                ChoiceChip(
                                    label = "$kbps",
                                    selected = settings.audioBitrateKbps == kbps,
                                    onClick = { vm.setAudioBitrate(kbps) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    text = if (settings.audioSource == AudioSource.INTERNAL) {
                        "System audio uses Android playback capture. Apps must allow capture, so some games and DRM media will be silent. Microphone permission is still requested for the idle level meter."
                    } else {
                        "Microphone permission is requested the first time you record. The mixer meter is measured live from the microphone, never simulated."
                    },
                )
            }
        }

        item {
            SettingsSection(
                title = "Recording",
                subtitle = "File output and storage",
            ) {
                LabelValue("Container", "MP4")
                LabelValue("Video codec", "H.264 / AVC")
                LabelValue(
                    "Audio codec",
                    if (settings.audioSource == AudioSource.NONE) "Disabled" else "AAC-LC",
                )
                LabelValue("Video bitrate", "${settings.effectiveBitrateKbps()} kb/s")
                LabelValue("Storage", "Movies/VANTA Live")
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    text = "Recordings are written into MediaStore, so they appear in your gallery and need no storage permission on Android 10+. Deleting a clip in the Library removes the gallery file too.",
                )
            }
        }

        item {
            SettingsSection(
                title = "Performance",
                subtitle = "Measured on this device; nothing is simulated.",
            ) {
                ToggleRow(
                    title = "Low-power encoding",
                    description = "VBR bitrate mode and lowest encoder priority. Helps thermals on long sessions.",
                    checked = settings.lowPowerMode,
                    onCheckedChange = vm::setLowPowerMode,
                )
                ToggleRow(
                    title = "Keep screen on",
                    description = "Stops the display from sleeping while VANTA is in the foreground.",
                    checked = settings.keepScreenOn,
                    onCheckedChange = vm::setKeepScreenOn,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VantaBg)
                        .border(1.dp, VantaBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = vm.encoderReport,
                        color = VantaMuted,
                        fontSize = 9.sp,
                        lineHeight = 14.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        item {
            SettingsSection(
                title = "Appearance",
                subtitle = "The approved VANTA Live identity.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeTile(
                        title = "Dark",
                        subtitle = "VANTA signature",
                        selected = true,
                        enabled = true,
                        modifier = Modifier.weight(1f),
                    )
                    ThemeTile(
                        title = "Light",
                        subtitle = "Planned",
                        selected = false,
                        enabled = false,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                SectionLabel(text = "Accent")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(VantaGradients.action))
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "ELECTRIC PURPLE  →  CYAN",
                        color = Color(0xFF10041C),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(VantaPurple, Color(0xFFA855F7), VantaCyan, VantaSurfaceElevated).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, VantaBorder, CircleShape),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Locked in V1",
                        color = VantaFaint,
                        fontSize = 9.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    text = "Accent customization is planned for a later release. V1 keeps the approved purple and cyan identity so the brand stays consistent.",
                )
            }
        }

        item {
            SettingsSection(
                title = "Privacy & legal",
                subtitle = "Offline by design. Nothing leaves this device.",
            ) {
                LabelValue("Data collection", "None")
                LabelValue("Network access", "Not requested")
                LabelValue("Account", "Not required")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VantaButton(
                        text = "Privacy",
                        onClick = onOpenPrivacy,
                        primary = false,
                        glyph = Glyph.LOCK,
                    )
                    VantaButton(
                        text = "Licenses",
                        onClick = onOpenLicenses,
                        primary = false,
                        glyph = Glyph.LINK,
                    )
                }
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    text = "VANTA Live V1 has no analytics, no ads and no internet permission. " +
                        "Recordings, scenes and settings stay on your phone.",
                )
            }
        }

        item {
            SettingsSection(
                title = "About",
                subtitle = null,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VantaWordmark(markSize = 40.dp, textSize = 23, showSlogan = true)
                }
                Spacer(Modifier.height(10.dp))
                LabelValue("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                LabelValue("Platform", "Android ${Build.VERSION.RELEASE} • API ${Build.VERSION.SDK_INT}")
                LabelValue("Licence", "Apache License 2.0")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VantaButton(
                        text = "GitHub",
                        onClick = { runCatching { uriHandler.openUri(GITHUB_URL) } },
                        primary = false,
                        glyph = Glyph.LINK,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = GITHUB_URL,
                    color = VantaFaint,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Your stream. Your vision.",
                    color = VantaCyan.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                )
                Text(
                    text = "© 2026 VANTA Live",
                    color = VantaFaint,
                    fontSize = 9.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String?,
    content: @Composable ColumnScope.() -> Unit,
) {
    VantaPanel {
        SectionLabel(text = title)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = VantaMuted,
                fontSize = 10.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun PresetTile(
    preset: VideoPreset,
    selected: Boolean,
    supported: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    selected -> VantaPurple.copy(alpha = 0.16f)
                    supported -> VantaSurface
                    else -> VantaSurface.copy(alpha = 0.45f)
                },
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = when {
                    selected -> VantaPurple
                    supported -> VantaBorder
                    else -> VantaBorder.copy(alpha = 0.55f)
                },
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(enabled = supported, onClick = onClick)
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = preset.label,
                color = if (supported) VantaText else VantaFaint,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                VantaIcon(Glyph.CHECK, Modifier.size(14.dp), VantaCyan)
            }
        }
        Text(
            text = if (supported) preset.description else "Not supported here",
            color = if (supported) VantaMuted else VantaFaint,
            fontSize = 8.sp,
            maxLines = 2,
            minLines = 2,
        )
    }
}

@Composable
private fun AudioOptionRow(
    source: AudioSource,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) VantaPurple.copy(alpha = 0.14f) else VantaSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) VantaPurple else VantaBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) VantaCyan else VantaBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(VantaCyan),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = source.label,
                color = VantaText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = source.description,
                color = VantaMuted,
                fontSize = 9.sp,
            )
        }
        if (source == AudioSource.INTERNAL) {
            Text(
                text = "EXPERIMENTAL",
                color = VantaFaint,
                fontSize = 7.sp,
                letterSpacing = 0.6.sp,
            )
        }
    }
}

@Composable
private fun ThemeTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    selected -> VantaPurple.copy(alpha = 0.16f)
                    enabled -> VantaSurface
                    else -> VantaSurface.copy(alpha = 0.45f)
                },
            )
            .border(
                1.dp,
                if (selected) VantaPurple else VantaBorder,
                RoundedCornerShape(12.dp),
            )
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) VantaBg else VantaSurfaceElevated)
                    .border(1.dp, if (selected) VantaCyan.copy(alpha = 0.6f) else VantaBorder, RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                color = if (enabled) VantaText else VantaFaint,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = if (enabled) VantaMuted else VantaFaint,
            fontSize = 8.sp,
        )
    }
}
