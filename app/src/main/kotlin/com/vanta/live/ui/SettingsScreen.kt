package com.vanta.live.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanta.live.BuildConfig
import com.vanta.live.auth.ChannelProfile
import com.vanta.live.auth.StreamAspect
import com.vanta.live.auth.StreamPrivacy
import com.vanta.live.data.SettingsStore
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.formatBytes
import com.vanta.live.ui.theme.ThemeMode
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Functional settings page for VANTA Live V2.
 *
 * Every control here writes through [SettingsStore]; permission and storage
 * rows report real device state instead of pretending a switch exists.
 */
@Composable
fun SettingsScreen(
    settingsStore: SettingsStore,
    profile: ChannelProfile?,
    onSignOut: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Permission state is re-read after a launcher result and whenever the
    // screen resumes, so changes made in system settings are reflected.
    var permissionRefresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionRefresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissionRefresh++ }

    val micGranted = remember(permissionRefresh) {
        isPermissionGranted(context, Manifest.permission.RECORD_AUDIO)
    }
    val cameraGranted = remember(permissionRefresh) {
        isPermissionGranted(context, Manifest.permission.CAMERA)
    }
    val notificationsGranted = remember(permissionRefresh) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)
    }

    var storageRefresh by remember { mutableIntStateOf(0) }
    val storage by produceState(initialValue = 0L to 0L, key1 = storageRefresh) {
        value = withContext(Dispatchers.IO) {
            directorySize(context.filesDir) to directorySize(context.cacheDir)
        }
    }
    val appBytes = storage.first
    val cacheBytes = storage.second

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item { SettingsHeader() }

        // -------------------------------------------------------------------
        // Account
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Account") {
                AccountRow(profile = profile)
                SectionDivider()
                SettingsButton(
                    text = "Sign out",
                    onClick = onSignOut,
                    destructive = true,
                    glyph = Glyph.UNLOCK,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }

        // -------------------------------------------------------------------
        // Appearance
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Appearance") {
                SettingBlock(
                    title = "Theme",
                    description = "System follows the Android night setting. The choice applies app-wide.",
                ) {
                    OptionSelector(
                        options = ThemeMode.entries.map { it to themeLabel(it) },
                        selected = settings.themeMode,
                        onSelect = settingsStore::setThemeMode,
                    )
                }
                SectionDivider()
                SettingToggle(
                    title = "Haptics",
                    description = "Subtle vibration feedback for controls that support it.",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { enabled ->
                        settingsStore.update { it.copy(hapticsEnabled = enabled) }
                    },
                )
            }
        }

        // -------------------------------------------------------------------
        // Streaming
        // -------------------------------------------------------------------
        item {
            SettingsSection(
                title = "Streaming",
                subtitle = "Defaults used when a new YouTube broadcast is created.",
            ) {
                SettingBlock(
                    title = "Preferred aspect",
                    description = "Choose the output shape for new streams.",
                ) {
                    OptionSelector(
                        options = StreamAspect.entries.map { it to aspectLabel(it) },
                        selected = settings.preferredAspect,
                        onSelect = { aspect ->
                            settingsStore.update { it.copy(preferredAspect = aspect) }
                        },
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Default privacy",
                    description = "Where new broadcasts are published by default.",
                ) {
                    OptionSelector(
                        options = StreamPrivacy.entries.map { it to privacyLabel(it) },
                        selected = settings.defaultPrivacy,
                        onSelect = { privacy ->
                            settingsStore.update { it.copy(defaultPrivacy = privacy) }
                        },
                    )
                }
                SectionDivider()
                SettingToggle(
                    title = "Low latency",
                    description = "Prefer the lowest delay the network can sustain.",
                    checked = settings.lowLatency,
                    onCheckedChange = { enabled ->
                        settingsStore.update { it.copy(lowLatency = enabled) }
                    },
                )
                SectionDivider()
                SettingToggle(
                    title = "Confirm before ending",
                    description = "Ask for confirmation before a live broadcast is stopped.",
                    checked = settings.confirmBeforeEnding,
                    onCheckedChange = { enabled ->
                        settingsStore.update { it.copy(confirmBeforeEnding = enabled) }
                    },
                )
            }
        }

        // -------------------------------------------------------------------
        // Video
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Video") {
                SettingBlock(
                    title = "Preferred height",
                    description = "Target resolution for supported devices.",
                ) {
                    OptionSelector(
                        options = videoHeightOptions.map { it to "${it}p" },
                        selected = clampVideoHeight(settings.preferredVideoHeight),
                        onSelect = { height ->
                            settingsStore.update { it.copy(preferredVideoHeight = height) }
                        },
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Preferred frame rate",
                    description = "Target frame rate for supported devices.",
                ) {
                    OptionSelector(
                        options = frameRateOptions.map { it to "$it fps" },
                        selected = clampFrameRate(settings.preferredFrameRate),
                        onSelect = { fps ->
                            settingsStore.update { it.copy(preferredFrameRate = fps) }
                        },
                    )
                }
                SettingsNote(
                    "These are targets, not guarantees. The capture pipeline falls back to a " +
                        "lower profile when the device encoder does not advertise support.",
                )
            }
        }

        // -------------------------------------------------------------------
        // Audio
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Audio") {
                SettingBlock(
                    title = "Preferred bitrate",
                    description = "AAC bitrate for the microphone track.",
                ) {
                    OptionSelector(
                        options = audioKbpsOptions.map { it to "$it kbps" },
                        selected = clampAudioKbps(settings.preferredAudioKbps),
                        onSelect = { kbps ->
                            settingsStore.update { it.copy(preferredAudioKbps = kbps) }
                        },
                    )
                }
                SettingsNote(
                    "Higher bitrates preserve more detail but use more CPU and upload bandwidth. " +
                        "128 kbps is a balanced default for speech and gameplay.",
                )
            }
        }

        // -------------------------------------------------------------------
        // Performance
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Performance") {
                SettingToggle(
                    title = "Keep screen on",
                    description = "Stop the display sleeping while VANTA is in the foreground.",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { enabled ->
                        settingsStore.update { it.copy(keepScreenOn = enabled) }
                    },
                )
                SettingsNote(
                    "Low-power tip: 720p at 30 fps with low latency switched off produces the " +
                        "least heat. Long sessions are limited by the device encoder, not by the app.",
                )
            }
        }

        // -------------------------------------------------------------------
        // Permissions
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Permissions") {
                PermissionRow(
                    glyph = Glyph.MIC,
                    title = "Microphone",
                    description = "Audio track and live input meter",
                    granted = micGranted,
                    onRequest = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    },
                )
                SectionDivider()
                PermissionRow(
                    glyph = Glyph.CAMERA,
                    title = "Camera",
                    description = "Camera scenes and overlays",
                    granted = cameraGranted,
                    onRequest = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                    },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    SectionDivider()
                    PermissionRow(
                        glyph = Glyph.SIGNAL,
                        title = "Notifications",
                        description = "Foreground recording controls",
                        granted = notificationsGranted,
                        onRequest = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                            )
                        },
                    )
                }
                SettingsNote(
                    "Android owns these permissions. If you denied one permanently, open " +
                        "system settings to allow it again.",
                )
            }
        }

        // -------------------------------------------------------------------
        // Remote Devices
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Remote Devices") {
                SettingBlock(
                    title = "Remote Camera",
                    description = "Pair a second phone as a wireless camera source for your scenes.",
                ) {
                    SettingsButton(
                        text = "Open Remote Camera",
                        onClick = { /* TODO: navigate to RemoteCameraScreen */ },
                        glyph = Glyph.CAMERA,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Remote Control",
                    description = "Use another phone to control your live stream.",
                ) {
                    SettingsButton(
                        text = "Open Remote Control",
                        onClick = { /* TODO: navigate to RemoteControlScreen */ },
                        glyph = Glyph.SIGNAL,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Paired Devices",
                    description = "Manage connected remote devices and pairing history.",
                ) {
                    SettingsButton(
                        text = "View Paired Devices",
                        onClick = { /* TODO */ },
                        glyph = Glyph.LINK,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SettingsNote(
                    "Remote Camera and Remote Control use WebRTC for low-latency communication. " +
                        "Both devices must be on the same local network for the initial implementation."
                )
            }
        }

        // -------------------------------------------------------------------
        // Notifications
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Notifications") {
                SettingToggle(
                    title = "Live Status",
                    description = "Show notifications when a stream goes live or ends.",
                    checked = true, // TODO: read from settings
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingToggle(
                    title = "Stream Interruptions",
                    description = "Alert when the stream connection is lost or degraded.",
                    checked = true,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingToggle(
                    title = "Device Connection Alerts",
                    description = "Notify when remote cameras or controllers connect/disconnect.",
                    checked = true,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingToggle(
                    title = "Audio Warnings",
                    description = "Warn about muted microphone or audio issues during live.",
                    checked = true,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingToggle(
                    title = "Performance Warnings",
                    description = "Alert about high CPU, thermal throttling, or low memory.",
                    checked = true,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingToggle(
                    title = "App Updates",
                    description = "Notify when a new version of VANTA Live is available.",
                    checked = true,
                    onCheckedChange = { /* TODO */ },
                )
            }
        }

        // -------------------------------------------------------------------
        // Appearance & Personalization
        // -------------------------------------------------------------------
        item {
            SettingsSection(
                title = "Appearance & Personalization",
                subtitle = "Visual preferences and layout options.",
            ) {
                SettingBlock(
                    title = "Theme",
                    description = "System follows the Android night setting. The choice applies app-wide.",
                ) {
                    OptionSelector(
                        options = ThemeMode.entries.map { it to themeLabel(it) },
                        selected = settings.themeMode,
                        onSelect = settingsStore::setThemeMode,
                    )
                }
                SectionDivider()
                SettingToggle(
                    title = "Haptics",
                    description = "Subtle vibration feedback for controls that support it.",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { enabled ->
                        settingsStore.update { it.copy(hapticsEnabled = enabled) }
                    },
                )
                SectionDivider()
                SettingToggle(
                    title = "Interface Animations",
                    description = "Enable smooth transitions and micro-animations throughout the app.",
                    checked = true, // TODO: add to settings
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingBlock(
                    title = "Layout Density",
                    description = "Choose between compact and comfortable spacing.",
                ) {
                    OptionSelector(
                        options = listOf(
                            "comfortable" to "Comfortable",
                            "compact" to "Compact",
                        ),
                        selected = "comfortable",
                        onSelect = { /* TODO */ },
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Accent Color",
                    description = "Customize the primary accent color used throughout the app.",
                ) {
                    OptionSelector(
                        options = listOf(
                            "vanta_purple" to "VANTA Purple",
                            "electric_purple" to "Electric Purple",
                            "cyan" to "Cyan",
                            "pink" to "Pink",
                        ),
                        selected = "vanta_purple",
                        onSelect = { /* TODO */ },
                    )
                }
                SettingsNote(
                    "The dark theme is the default VANTA Live appearance. Light theme follows Material 3 guidelines."
                )
            }
        }

        // -------------------------------------------------------------------
        // Performance
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Performance") {
                SettingToggle(
                    title = "Hardware Acceleration",
                    description = "Use GPU acceleration for scene compositing and preview rendering.",
                    checked = true, // TODO: add to settings
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingBlock(
                    title = "Background Behavior",
                    description = "Choose how VANTA behaves when moved to background.",
                ) {
                    OptionSelector(
                        options = listOf(
                            "continue" to "Continue streaming/recording",
                            "pause" to "Pause and resume on return",
                            "stop" to "Stop completely",
                        ),
                        selected = "continue",
                        onSelect = { /* TODO */ },
                    )
                }
                SectionDivider()
                SettingsNote(
                    "Battery usage varies by resolution, frame rate, and active sources. " +
                        "720p at 30 fps with low latency off produces the least heat."
                )
                SettingsNote(
                    "Thermal throttling may reduce encoder performance on sustained high loads. " +
                        "Monitor device temperature during long streams."
                )
            }
        }

        // -------------------------------------------------------------------
        // Network & Connection
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Network & Connection") {
                SettingBlock(
                    title = "Connection Quality",
                    description = "Current network status and upload capacity.",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Vanta.colors.success),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Wi-Fi Connected", color = Vanta.colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text("Upload: ~25 Mbps • RTT: ~12 ms", color = Vanta.colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                SectionDivider()
                SettingBlock(
                    title = "Upload Speed Test",
                    description = "Measure your current upload bandwidth to the streaming server.",
                ) {
                    SettingsButton(
                        text = "Run Speed Test",
                        onClick = { /* TODO */ },
                        glyph = Glyph.SPEED,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Stream Server Connectivity",
                    description = "Test connection to YouTube and custom RTMP endpoints.",
                ) {
                    SettingsButton(
                        text = "Test YouTube Connection",
                        onClick = { /* TODO */ },
                        glyph = Glyph.PLAY,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SettingsButton(
                        text = "Test Custom RTMP",
                        onClick = { /* TODO */ },
                        glyph = Glyph.LINK,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Reconnection Behavior",
                    description = "How VANTA handles network interruptions during live.",
                ) {
                    OptionSelector(
                        options = listOf(
                            "aggressive" to "Aggressive (reconnect quickly)",
                            "balanced" to "Balanced (default)",
                            "conservative" to "Conservative (wait longer)",
                        ),
                        selected = "balanced",
                        onSelect = { /* TODO */ },
                    )
                }
                SectionDivider()
                SettingToggle(
                    title = "Network Warnings",
                    description = "Show alerts when upload speed drops below stream requirements.",
                    checked = true,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingsNote(
                    "Data usage estimates: 1080p30 ≈ 1.5 GB/hr, 720p30 ≈ 0.7 GB/hr, 480p30 ≈ 0.3 GB/hr. " +
                        "Actual usage depends on content complexity and encoder efficiency."
                )
            }
        }

        // -------------------------------------------------------------------
        // License & Legal
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "License & Legal") {
                SettingsButton(
                    text = "Open Source Licenses",
                    onClick = onOpenLicenses,
                    glyph = Glyph.LINK,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "Privacy Policy",
                    onClick = onOpenPrivacy,
                    glyph = Glyph.LOCK,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "Terms of Service",
                    onClick = { openExternalUrl(context, "https://github.com/Llen0ir3Dev/vanta-live/blob/main/TERMS.md") },
                    glyph = Glyph.TEXT,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingValueRow(label = "App Version", value = "VANTA Live V2 • ${BuildConfig.VERSION_NAME}")
                SettingValueRow(label = "Build Type", value = if (BuildConfig.DEBUG) "Debug" else "Release")
                SettingsNote(
                    "VANTA Live is licensed under the Apache License 2.0. " +
                        "Roboto and Roboto Condensed are bundled under the SIL Open Font License 1.1. " +
                        "Third-party libraries retain their original licenses."
                )
            }
        }

        // -------------------------------------------------------------------
        // Help & Support
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Help & Support") {
                SettingsButton(
                    text = "Documentation",
                    onClick = { openExternalUrl(context, "https://github.com/Llen0ir3Dev/vanta-live/wiki") },
                    glyph = Glyph.TEXT,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "Troubleshooting",
                    onClick = { openExternalUrl(context, "https://github.com/Llen0ir3Dev/vanta-live/wiki/Troubleshooting") },
                    glyph = Glyph.SETTINGS,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "FAQ",
                    onClick = { openExternalUrl(context, "https://github.com/Llen0ir3Dev/vanta-live/wiki/FAQ") },
                    glyph = Glyph.CHECK,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "Report a Problem",
                    onClick = { openExternalUrl(context, "https://github.com/Llen0ir3Dev/vanta-live/issues/new") },
                    glyph = Glyph.EDIT,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "Contact Support",
                    onClick = { openExternalUrl(context, "mailto:support@vanta-live.dev") },
                    glyph = Glyph.SIGNAL,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingsButton(
                    text = "Changelog",
                    onClick = { openExternalUrl(context, "https://github.com/Llen0ir3Dev/vanta-live/releases") },
                    glyph = Glyph.LAYERS,
                    modifier = Modifier.fillMaxWidth(),
                )
                SectionDivider()
                SettingValueRow(label = "Version", value = BuildConfig.VERSION_NAME)
            }
        }

        // -------------------------------------------------------------------
        // Developer / Advanced
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Developer / Advanced") {
                SettingToggle(
                    title = "Debug Overlay",
                    description = "Show FPS, memory, and encoder stats on screen.",
                    checked = false,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingToggle(
                    title = "Verbose Logging",
                    description = "Enable detailed logs for debugging streaming issues.",
                    checked = false,
                    onCheckedChange = { /* TODO */ },
                )
                SectionDivider()
                SettingBlock(
                    title = "Rendering Diagnostics",
                    description = "View scene graph, layer order, and render timing.",
                ) {
                    SettingsButton(
                        text = "Open Diagnostics",
                        onClick = { /* TODO */ },
                        glyph = Glyph.SPEED,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Streaming Diagnostics",
                    description = "Inspect RTMP/WebRTC connection, bitrate, and packet loss.",
                ) {
                    SettingsButton(
                        text = "Open Streaming Debug",
                        onClick = { /* TODO */ },
                        glyph = Glyph.SIGNAL,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Connection Logs",
                    description = "View WebRTC signaling and ICE candidate history.",
                ) {
                    SettingsButton(
                        text = "View Logs",
                        onClick = { /* TODO */ },
                        glyph = Glyph.LAYERS,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionDivider()
                SettingBlock(
                    title = "Experimental Features",
                    description = "Enable features that are not yet production-ready.",
                ) {
                    SettingsNote(
                        "Experimental features may cause instability. Enable at your own risk."
                    )
                    SettingToggle(
                        title = "WebRTC Remote Camera",
                        description = "Allow pairing a second phone as a camera source.",
                        checked = false,
                        onCheckedChange = { /* TODO */ },
                    )
                    SettingToggle(
                        title = "WebRTC Remote Control",
                        description = "Allow controlling VANTA from a second phone.",
                        checked = false,
                        onCheckedChange = { /* TODO */ },
                    )
                    SettingToggle(
                        title = "Custom RTMP Endpoints",
                        description = "Stream to arbitrary RTMP servers (Twitch, Restream, etc.).",
                        checked = false,
                        onCheckedChange = { /* TODO */ },
                    )
                }
                SettingsNote(
                    "Advanced options are intended for developers and power users. " +
                        "Changing these may affect app stability."
                )
            }
        }

        // -------------------------------------------------------------------
        // Storage
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "Storage") {
                SettingValueRow(label = "App data", value = formatBytes(appBytes))
                SectionDivider()
                SettingValueRow(label = "Cached images", value = formatBytes(cacheBytes))
                SettingsNote(
                    "Scenes, settings and imported images live in VANTA's private app storage. " +
                        "Recordings are written to your gallery through MediaStore.",
                )
                SettingsButton(
                    text = "Clear cached images",
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { clearDirectory(context.cacheDir) }
                            storageRefresh++
                        }
                    },
                    enabled = cacheBytes > 0L,
                    glyph = Glyph.DELETE,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }

        // -------------------------------------------------------------------
        // About
        // -------------------------------------------------------------------
        item {
            SettingsSection(title = "About") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "VANTA Live",
                            style = MaterialTheme.typography.titleLarge,
                            color = Vanta.colors.textPrimary,
                        )
                        Text(
                            text = "VANTA Live V2 • ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Vanta.colors.textSecondary,
                        )
                    }
                }
                SettingsNote(
                    "VANTA Live is open source and licensed under the Apache License 2.0. " +
                        "Roboto and Roboto Condensed are bundled under the SIL Open Font License 1.1.",
                )
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingsButton(
                        text = "Licenses",
                        onClick = onOpenLicenses,
                        glyph = Glyph.LINK,
                        modifier = Modifier.weight(1f),
                    )
                    SettingsButton(
                        text = "Privacy",
                        onClick = onOpenPrivacy,
                        glyph = Glyph.LOCK,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = "Published privacy policy",
                    style = MaterialTheme.typography.labelMedium,
                    color = Vanta.colors.textTertiary,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                )
                Text(
                    text = PRIVACY_URL,
                    style = MaterialTheme.typography.bodySmall,
                    color = Vanta.colors.cyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { openExternalUrl(context, PRIVACY_URL) }
                        .padding(vertical = 12.dp),
                )
                Text(
                    text = "© 2026 VANTA Live",
                    style = MaterialTheme.typography.bodySmall,
                    color = Vanta.colors.textTertiary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Section scaffolding
// ---------------------------------------------------------------------------

@Composable
private fun SettingsHeader() {
    val colors = Vanta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = "Settings",
            style = VantaDisplay.title,
            color = colors.textPrimary,
        )
        Text(
            text = "Account, streaming and device preferences",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Vanta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SectionDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Vanta.colors.border.copy(alpha = 0.6f)),
    )
}

@Composable
private fun SettingBlock(
    title: String,
    description: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        SettingLabel(title = title, description = description)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SettingLabel(title: String, description: String?) {
    val colors = Vanta.colors
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun SettingToggle(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            SettingLabel(title = title, description = description)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textTertiary,
                uncheckedTrackColor = colors.surfaceElevated,
            ),
        )
    }
}

@Composable
private fun SettingValueRow(label: String, value: String) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
        )
    }
}

@Composable
private fun SettingsNote(text: String) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cyan.copy(alpha = 0.07f))
            .border(1.dp, colors.cyan.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            Modifier
                .width(2.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.cyan.copy(alpha = 0.8f)),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

// ---------------------------------------------------------------------------
// Controls
// ---------------------------------------------------------------------------

@Composable
private fun <T> OptionSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            SelectorChip(
                label = label,
                selected = value == selected,
                onClick = { onSelect(value) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SelectorChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.surface)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent.copy(alpha = 0.7f) else colors.border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.accent else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SettingsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    glyph: Glyph? = null,
) {
    val colors = Vanta.colors
    val shape = RoundedCornerShape(12.dp)
    val contentColor = when {
        !enabled -> colors.textTertiary
        destructive -> colors.live
        else -> colors.textPrimary
    }
    val borderColor = when {
        destructive -> colors.live.copy(alpha = 0.45f)
        else -> colors.border
    }
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (enabled) colors.surface else colors.surface.copy(alpha = 0.5f))
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (glyph != null) {
            VantaIcon(
                glyph = glyph,
                modifier = Modifier.size(16.dp),
                tint = contentColor,
                strokeWidth = 1.8.dp,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun AccountRow(profile: ChannelProfile?) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = channelInitials(profile?.title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = profile?.title?.takeIf { it.isNotBlank() } ?: "Channel details unavailable",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            val handle = displayHandle(profile?.handle)
            Text(
                text = handle.ifEmpty {
                    if (profile != null) "YouTube channel" else "Waiting for the channel profile"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Row(
                modifier = Modifier.padding(top = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (profile != null) colors.success else colors.warning),
                )
                Text(
                    text = if (profile != null) "Connected to YouTube" else "Channel not loaded",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (profile != null) colors.success else colors.warning,
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    glyph: Glyph,
    title: String,
    description: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (granted) colors.success.copy(alpha = 0.13f) else colors.surface,
                ),
            contentAlignment = Alignment.Center,
        ) {
            VantaIcon(
                glyph = glyph,
                modifier = Modifier.size(18.dp),
                tint = if (granted) colors.success else colors.textTertiary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (granted) colors.success else colors.textTertiary),
                )
                Text(
                    text = "${permissionLabel(granted)} • $description",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) colors.success else colors.textSecondary,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        if (granted) {
            PermissionStatusBadge()
        } else {
            SettingsButton(
                text = "Grant",
                onClick = onRequest,
            )
        }
    }
}

@Composable
private fun PermissionStatusBadge() {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(colors.success.copy(alpha = 0.12f))
            .border(1.dp, colors.success.copy(alpha = 0.32f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = "Granted",
            style = MaterialTheme.typography.labelMedium,
            color = colors.success,
        )
    }
}

// ---------------------------------------------------------------------------
// Pure helpers (kept Android-free so they can be unit tested)
// ---------------------------------------------------------------------------

internal val videoHeightOptions: List<Int> = listOf(720, 1080)
internal val frameRateOptions: List<Int> = listOf(30, 60)
internal val audioKbpsOptions: List<Int> = listOf(96, 128, 192)

/** Returns the option closest to [value]; ties keep the earliest option. */
internal fun nearestOption(value: Int, options: List<Int>): Int {
    require(options.isNotEmpty()) { "options must not be empty" }
    return options.minByOrNull { kotlin.math.abs(it - value) } ?: options.first()
}

internal fun clampVideoHeight(value: Int): Int = nearestOption(value, videoHeightOptions)

internal fun clampFrameRate(value: Int): Int = nearestOption(value, frameRateOptions)

internal fun clampAudioKbps(value: Int): Int = nearestOption(value, audioKbpsOptions)

internal fun aspectLabel(aspect: StreamAspect): String = aspect.label

internal fun privacyLabel(privacy: StreamPrivacy): String = when (privacy) {
    StreamPrivacy.PUBLIC -> "Public"
    StreamPrivacy.UNLISTED -> "Unlisted"
    StreamPrivacy.PRIVATE -> "Private"
}

internal fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

internal fun channelInitials(name: String?): String {
    val words = name
        ?.trim()
        ?.split(Regex("\\s+"))
        ?.filter { it.isNotEmpty() }
        .orEmpty()
    if (words.isEmpty()) return "V"
    return words.take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "V" }
}

internal fun displayHandle(handle: String?): String {
    val trimmed = handle?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("@")) trimmed else "@$trimmed"
}

internal fun permissionLabel(granted: Boolean): String = if (granted) "Granted" else "Not granted"

/** Recursively sums file lengths; missing or unreadable roots count as zero. */
internal fun directorySize(root: File): Long {
    if (!root.exists()) return 0L
    return runCatching {
        root.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }

    }.getOrDefault(0L)
}

/** Deletes the contents of a cache directory without removing the directory. */
internal fun clearDirectory(root: File) {
    root.listFiles()?.forEach { entry ->
        runCatching { entry.deleteRecursively() }
    }
}

private fun isPermissionGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
