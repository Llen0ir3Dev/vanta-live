package com.vanta.live.ui

import android.os.Build
import androidx.compose.foundation.background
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
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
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
            ScreenHeader(
                title = "Settings",
                subtitle = "Capture, audio and performance",
                horizontalPadding = 0.dp,
            )
        }

        item {
            VantaSection(title = "Video", subtitle = "Only profiles this device's encoder advertises are enabled.") {
                VantaRow(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Active profile")
                        VantaText(text = vm.effectivePreset.label, style = titleSmall, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Encoder")
                        VantaText(text = encoderName, style = labelMedium, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(group))

                VideoPreset.values().toList().chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(inlineSm),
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
                    Spacer(Modifier.height(group))
                }

                InfoBanner(
                    message = "720p30 is the recommended default for 4 GB phones. Higher profiles are only offered when the hardware H.264 encoder reports support.",
                    variant = InfoVariant.Info,
                )
            }
        }

        item {
            VantaSection(title = "Audio", subtitle = "Microphone and playback capture") {
                AudioSource.values().forEach { source ->
                    AudioOptionRow(
                        source = source,
                        selected = source == settings.audioSource,
                        onClick = { vm.setAudioSource(source) },
                    )
                    Spacer(Modifier.height(inline))
                }

                if (settings.audioSource != AudioSource.NONE) {
                    Spacer(Modifier.height(inline))
                    VantaSlider(
                        label = "Input Gain",
                        value = settings.micGain,
                        valueRange = 0f..2f,
                        onValueChange = vm::setMicGain,
                        valueLabel = "${(settings.micGain * 100).roundToInt()}%",
                        accentColor = PurpleElectric,
                    )
                    Spacer(Modifier.height(group))

                    VantaLabel(text = "AAC Bitrate")
                    Spacer(Modifier.height(xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(inlineSm)) {
                        listOf(96, 128, 192, 256).forEach { kbps ->
                            Box(modifier = Modifier.weight(1f)) {
                                VantaChip(
                                    text = "$kbps",
                                    variant = if (settings.audioBitrateKbps == kbps) ChipVariant.Selected else ChipVariant.Default,
                                    onClick = { vm.setAudioBitrate(kbps) },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(group))
                InfoBanner(
                    message = if (settings.audioSource == AudioSource.INTERNAL) {
                        "System audio uses Android playback capture. Apps must allow capture, so some games and DRM media will be silent. Microphone permission is still requested for the idle level meter."
                    } else {
                        "Microphone permission is requested the first time you record. The mixer meter is measured live from the microphone, never simulated."
                    },
                    variant = if (settings.audioSource == AudioSource.INTERNAL) InfoVariant.Warning else InfoVariant.Info,
                )
            }
        }

        item {
            VantaSection(title = "Recording", subtitle = "File output and storage") {
                VantaRow(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Container")
                        VantaText(text = "MP4", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Video codec")
                        VantaText(text = "H.264 / AVC", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Audio codec")
                        VantaText(
                            text = if (settings.audioSource == AudioSource.NONE) "Disabled" else "AAC-LC",
                            style = labelMedium,
                            color = TextPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Video bitrate")
                        VantaText(text = "${settings.effectiveBitrateKbps()} kb/s", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Storage")
                        VantaText(text = "Movies/VANTA Live", style = labelMedium, color = TextPrimary)
                    }
                }

                Spacer(Modifier.height(group))
                InfoBanner(
                    message = "Recordings are written into MediaStore, so they appear in your gallery and need no storage permission on Android 10+. Deleting a clip in the Library removes the gallery file too.",
                    variant = InfoVariant.Info,
                )
            }
        }

        item {
            VantaSection(title = "Performance", subtitle = "Measured on this device; nothing is simulated.") {
                VantaToggle(
                    title = "Low-power encoding",
                    description = "VBR bitrate mode and lowest encoder priority. Helps thermals on long sessions.",
                    checked = settings.lowPowerMode,
                    onCheckedChange = vm::setLowPowerMode,
                    accentColor = PurpleElectric,
                )
                VantaToggle(
                    title = "Keep screen on",
                    description = "Stops the display from sleeping while VANTA is in the foreground.",
                    checked = settings.keepScreenOn,
                    onCheckedChange = vm::setKeepScreenOn,
                    accentColor = PurpleElectric,
                )
                Spacer(Modifier.height(group))

                VantaCard(elevated = true) {
                    VantaText(
                        text = vm.encoderReport,
                        style = monoSmall,
                        color = TextTertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(group),
                    )
                }
            }
        }

        item {
            VantaSection(title = "Appearance", subtitle = "The approved VANTA Live identity.") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(inlineSm),
                ) {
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
                Spacer(Modifier.height(group))

                VantaLabel(text = "Accent")
                Spacer(Modifier.height(inline))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(md))
                        .background(Brush.horizontalGradient(listOf(Purple, PurpleElectric, Cyan)))
                        .padding(vertical = group),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    VantaText(
                        text = "ELECTRIC PURPLE  →  CYAN",
                        style = monoMedium,
                        color = Color(0xFF10041C),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                }

                Spacer(Modifier.height(group))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(inlineSm),
                ) {
                    listOf(Purple, PurpleElectric, Cyan, SurfaceElevated).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, Border, CircleShape),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    VantaText(text = "Locked in V1", style = labelSmall, color = TextDisabled)
                }
                Spacer(Modifier.height(group))
                InfoBanner(
                    message = "Accent customization is planned for a later release. V1 keeps the approved purple and cyan identity so the brand stays consistent.",
                    variant = InfoVariant.Info,
                )
            }
        }

        item {
            VantaSection(
                title = "Privacy & Legal",
                subtitle = "Offline by design. Nothing leaves this device.",
            ) {
                VantaRow(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Data collection")
                        VantaText(text = "None", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Network access")
                        VantaText(text = "Not requested", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Account")
                        VantaText(text = "Not required", style = labelMedium, color = TextPrimary)
                    }
                }

                Spacer(Modifier.height(group))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(inlineSm),
                ) {
                    VantaButton(
                        text = "Privacy",
                        onClick = onOpenPrivacy,
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Medium,
                        leadingIcon = { VantaIcon(Glyph.LOCK, Modifier.size(16.dp), TextPrimary) },
                    )
                    VantaButton(
                        text = "Licenses",
                        onClick = onOpenLicenses,
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Medium,
                        leadingIcon = { VantaIcon(Glyph.LINK, Modifier.size(16.dp), TextPrimary) },
                    )
                }

                Spacer(Modifier.height(group))
                InfoBanner(
                    message = "VANTA Live V1 has no analytics, no ads and no internet permission. Recordings, scenes and settings stay on your phone.",
                    variant = InfoVariant.Success,
                )
            }
        }

        item {
            VantaSection(title = "About", subtitle = null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VantaWordmark(markSize = 40.dp, textSize = 23, showSlogan = true)
                }
                Spacer(Modifier.height(group))

                VantaRow(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Version")
                        VantaText(text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Platform")
                        VantaText(text = "Android ${Build.VERSION.RELEASE} • API ${Build.VERSION.SDK_INT}", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Licence")
                        VantaText(text = "Apache License 2.0", style = labelMedium, color = TextPrimary)
                    }
                }
                Spacer(Modifier.height(group))

                VantaButton(
                    text = "GitHub",
                    onClick = { runCatching { uriHandler.openUri(GITHUB_URL) } },
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Medium,
                    leadingIcon = { VantaIcon(Glyph.LINK, Modifier.size(16.dp), TextPrimary) },
                )
                Spacer(Modifier.height(group))
                VantaText(text = GITHUB_URL, style = monoSmall, color = TextDisabled, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(group))
                VantaText(text = "Your stream. Your vision.", style = bodyMedium, color = Cyan.copy(alpha = 0.8f))
                VantaText(text = "© 2026 VANTA Live", style = labelSmall, color = TextDisabled)
            }
        }
    }
}

@Composable
private fun VantaSection(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    VantaCard {
        VantaLabel(text = title)
        subtitle?.let {
            Spacer(Modifier.height(xs))
            VantaText(text = it, style = labelSmall, color = TextTertiary)
        }
        Spacer(Modifier.height(group))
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
            .clip(RoundedCornerShape(card))
            .background(
                when {
                    selected -> Purple.copy(alpha = 0.14f)
                    supported -> Surface
                    else -> Surface.copy(alpha = 0.45f)
                },
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = when {
                    selected -> Purple
                    supported -> Border
                    else -> Border.copy(alpha = 0.55f)
                },
                shape = RoundedCornerShape(card),
            )
            .clickable(enabled = supported, onClick = onClick)
            .padding(group),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VantaText(
                text = preset.label,
                style = labelLarge,
                color = if (supported) TextPrimary else TextDisabled,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                VantaIcon(Glyph.CHECK, Modifier.size(16.dp), Cyan)
            }
        }
        VantaText(
            text = if (supported) preset.description else "Not supported here",
            style = labelSmall,
            color = if (supported) TextSecondary else TextDisabled,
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
            .clip(RoundedCornerShape(card))
            .background(if (selected) Purple.copy(alpha = 0.12f) else Surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Purple else Border,
                shape = RoundedCornerShape(card),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = group, vertical = inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) Cyan else Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Cyan),
                )
            }
        }
        Spacer(Modifier.width(inline))
        Column(modifier = Modifier.weight(1f)) {
            VantaText(
                text = source.label,
                style = labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            VantaText(
                text = source.description,
                style = labelSmall,
                color = TextSecondary,
            )
        }
        if (source == AudioSource.INTERNAL) {
            VantaChip(text = "EXPERIMENTAL", variant = ChipVariant.Warning)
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
            .clip(RoundedCornerShape(card))
            .background(
                when {
                    selected -> Purple.copy(alpha = 0.14f)
                    enabled -> Surface
                    else -> Surface.copy(alpha = 0.45f)
                },
            )
            .border(
                1.dp,
                if (selected) Purple else Border,
                RoundedCornerShape(card),
            )
            .padding(group),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(md))
                    .background(if (selected) Background else SurfaceElevated)
                    .border(1.dp, if (selected) Cyan.copy(alpha = 0.6f) else Border, RoundedCornerShape(md)),
            )
            Spacer(Modifier.width(inline))
            VantaText(
                text = title,
                style = labelLarge,
                color = if (enabled) TextPrimary else TextDisabled,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(xs))
        VantaText(
            text = subtitle,
            style = labelSmall,
            color = if (enabled) TextSecondary else TextDisabled,
        )
    }
}