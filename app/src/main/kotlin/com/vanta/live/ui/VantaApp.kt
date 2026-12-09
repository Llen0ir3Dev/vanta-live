package com.vanta.live.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vanta.live.capture.RecordingService
import com.vanta.live.model.AudioSource
import com.vanta.live.recording.RecordingPhase
import com.vanta.live.recording.RecordingState
import com.vanta.live.streaming.StreamPhase
import com.vanta.live.streaming.StreamState
import com.vanta.live.streaming.StreamViewModel
import com.vanta.live.ui.StreamScreen
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaMark
import com.vanta.live.ui.components.formatDuration
import com.vanta.live.ui.theme.VantaBg
import com.vanta.live.ui.theme.VantaBgSecondary
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText
import com.vanta.live.ui.theme.VantaWarning
import kotlinx.coroutines.launch

private enum class VantaTab(
    val route: String,
    val label: String,
    val glyph: Glyph,
) {
    STUDIO("studio", "Studio", Glyph.STUDIO),
    SCENES("scenes", "Scenes", Glyph.SCENES),
    SOURCES("sources", "Sources", Glyph.SOURCES),
    REMOTE("remote", "Remote", Glyph.REMOTE),
    LIBRARY("library", "Library", Glyph.RECORDINGS),
    STREAM("stream", "Stream", Glyph.SIGNAL),
    SETTINGS("settings", "Settings", Glyph.SETTINGS),
}

@Composable
fun VantaApp() {
    val vm: StudioViewModel = viewModel()
    val streamVm: StreamViewModel = vm.streamViewModel
    val project by vm.project.collectAsStateWithLifecycle()
    val recording by vm.recording.collectAsStateWithLifecycle()
    val streamState by streamVm.streamState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var route by rememberSaveable { mutableStateOf(VantaTab.STUDIO.route) }
    var editorReturn by rememberSaveable { mutableStateOf(VantaTab.SCENES.route) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }

    val isEditor = route == "editor"
    val isLicenses = route == "licenses"
    val isPrivacy = route == "privacy"
    val showChrome = !isEditor && !isLicenses && !isPrivacy
    val activeTab = VantaTab.values().firstOrNull { it.route == route }

    LaunchedEffect(project.activeSceneId) {
        selectedSourceId = null
    }

    LaunchedEffect(project.settings.keepScreenOn) {
        if (project.settings.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    DisposableEffect(activity) {
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    LaunchedEffect(recording.notice) {
        val notice = recording.notice
        if (notice != null) {
            snackbarHostState.showSnackbar(notice)
            vm.consumeNotice()
        }
    }
    LaunchedEffect(recording.error) {
        val error = recording.error
        if (error != null) {
            snackbarHostState.showSnackbar(error, withDismissAction = true)
            vm.dismissRecordingError()
        }
    }
    LaunchedEffect(streamState.notice) {
        val notice = streamState.notice
        if (notice != null) {
            snackbarHostState.showSnackbar(notice)
            streamVm.consumeStreamNotice()
        }
    }
    LaunchedEffect(streamState.error) {
        val error = streamState.error
        if (error != null) {
            snackbarHostState.showSnackbar(error, withDismissAction = true)
            streamVm.dismissStreamError()
        }
    }

    val projectionManager = remember(context) {
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
    }
    var pendingStart by rememberSaveable { mutableStateOf(false) }
    var pendingStreamStart by rememberSaveable { mutableStateOf(false) }

    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            if (pendingStart) {
                // Recording start
                val settings = vm.settingsForRecording()
                val intent = RecordingService.buildStartIntent(
                    context = context,
                    resultCode = result.resultCode,
                    data = data,
                    settings = settings,
                    preset = vm.effectivePreset,
                )
                runCatching { ContextCompat.startForegroundService(context, intent) }
                    .onFailure { error ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Could not start screen capture: ${error.message ?: "unknown error"}",
                            )
                        }
                    }
            } else if (pendingStreamStart) {
                // Streaming start
                pendingStreamStart = false
                streamVm.startStreaming(activity!!, result.resultCode, data)
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Screen capture permission was not granted.")
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == false) {
            vm.notifyUser("Microphone permission denied — recording will be video only.")
            streamVm.notifyUser("Microphone permission denied — stream will be video only.")
        }
        if (pendingStart) {
            pendingStart = false
            val manager = projectionManager
            if (manager == null) {
                vm.notifyUser("Screen capture is unavailable on this device.")
            } else {
                runCatching { projectionLauncher.launch(manager.createScreenCaptureIntent()) }
                    .onFailure {
                        vm.notifyUser("Could not open the screen-capture prompt.")
                    }
            }
        }
        if (pendingStreamStart) {
            pendingStreamStart = false
            val manager = projectionManager
            if (manager == null) {
                streamVm.notifyUser("Screen capture is unavailable on this device.")
            } else {
                runCatching { projectionLauncher.launch(manager.createScreenCaptureIntent()) }
                    .onFailure {
                        streamVm.notifyUser("Could not open the screen-capture prompt.")
                    }
            }
        }
    }

    fun requestRecording() {
        if (recording.isRunningOrBusy) return
        val manager = projectionManager
        if (manager == null) {
            vm.notifyUser("Screen capture is unavailable on this device.")
            return
        }
        val needed = buildList {
            if (project.settings.audioSource != AudioSource.NONE &&
                !granted(Manifest.permission.RECORD_AUDIO)
            ) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) {
            runCatching { projectionLauncher.launch(manager.createScreenCaptureIntent()) }
                .onFailure { vm.notifyUser("Could not open the screen-capture prompt.") }
        } else {
            pendingStart = true
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun requestStreaming() {
        if (streamState.isRunningOrBusy || recording.isRunningOrBusy) return
        val manager = projectionManager
        if (manager == null) {
            streamVm.notifyUser("Screen capture is unavailable on this device.")
            return
        }
        if (!streamVm.validateConfig()) {
            streamVm.notifyUser("Stream not configured. Open Stream tab to set up.")
            route = VantaTab.STREAM.route
            return
        }
        val needed = buildList {
            if (!granted(Manifest.permission.RECORD_AUDIO)) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) {
            runCatching { projectionLauncher.launch(manager.createScreenCaptureIntent()) }
                .onFailure { streamVm.notifyUser("Could not open the screen-capture prompt.") }
        } else {
            pendingStreamStart = true
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun openEditor(returnTo: String) {
        editorReturn = returnTo
        route = "editor"
    }

    BackHandler(enabled = isEditor || isLicenses || isPrivacy) {
        route = when {
            isEditor -> editorReturn
            isPrivacy -> VantaTab.SETTINGS.route
            else -> VantaTab.SETTINGS.route
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A0A18), VantaBg, VantaBg)),
            ),
    ) {
        val wide = maxWidth > maxHeight && maxWidth >= 700.dp
        val safeChrome = Modifier
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
            )
            .then(if (wide || !showChrome) Modifier.navigationBarsPadding() else Modifier)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = VantaSurfaceElevated,
                        contentColor = VantaText,
                        actionColor = VantaCyan,
                    )
                }
            },
            bottomBar = {
                if (!wide && showChrome) {
                    Column {
                        if (route != VantaTab.STUDIO.route && recording.isActive) {
                            RecordingBanner(
                                recording = recording,
                                onClick = { route = VantaTab.STUDIO.route },
                            )
                        }
                        if (route != VantaTab.STREAM.route && streamState.isActive) {
                            StreamBanner(
                                streamState = streamState,
                                onClick = { route = VantaTab.STREAM.route },
                            )
                        }
                        VantaBottomBar(
                            active = route,
                            onSelect = { route = it },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(safeChrome),
            ) {
                if (wide && showChrome) {
                    VantaRail(
                        active = route,
                        onSelect = { route = it },
                    )
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        isLicenses -> LicensesScreen(
                            onBack = { route = VantaTab.SETTINGS.route },
                        )
                        isPrivacy -> PrivacyScreen(
                            onBack = { route = VantaTab.SETTINGS.route },
                        )
                        isEditor -> SceneEditorScreen(
                            vm = vm,
                            selectedSourceId = selectedSourceId,
                            onSelectSource = { selectedSourceId = it },
                            onBack = { route = editorReturn },
                        )
                        else -> when (activeTab ?: VantaTab.STUDIO) {
                            VantaTab.STUDIO -> StudioScreen(
                                vm = vm,
                                selectedSourceId = selectedSourceId,
                                onSelectSource = { selectedSourceId = it },
                                onEditScene = { openEditor(VantaTab.STUDIO.route) },
                                onOpenSettings = { route = VantaTab.SETTINGS.route },
                                onStartRecording = { requestRecording() },
                                onStartStreaming = { requestStreaming() },
                            )
                            VantaTab.SCENES -> ScenesScreen(
                                vm = vm,
                                onEditScene = { openEditor(VantaTab.SCENES.route) },
                                onSelectSource = { selectedSourceId = it },
                            )
                            VantaTab.SOURCES -> SourcesScreen(
                                vm = vm,
                                selectedSourceId = selectedSourceId,
                                onSelectSource = { selectedSourceId = it },
                            )
                            VantaTab.REMOTE -> RemoteCameraScreen(
                                onGoToStudio = { route = VantaTab.STUDIO.route },
                            )
                            VantaTab.LIBRARY -> RecordingsScreen(
                                vm = vm,
                                onGoToStudio = { route = VantaTab.STUDIO.route },
                            )
                            VantaTab.STREAM -> StreamScreen(
                                vm = vm,
                                streamVm = streamVm,
                                onGoToStudio = { route = VantaTab.STUDIO.route },
                            )
                            VantaTab.SETTINGS -> SettingsScreen(
                                vm = vm,
                                onOpenLicenses = { route = "licenses" },
                                onOpenPrivacy = { route = "privacy" },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingBanner(
    recording: RecordingState,
    onClick: () -> Unit,
) {
    val paused = recording.phase == RecordingPhase.PAUSED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VantaLive.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (paused) VantaWarning else VantaLive),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = if (paused) "PAUSED" else "REC",
            color = if (paused) VantaWarning else VantaLive,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatDuration(recording.elapsedMs),
            color = VantaText,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "Open Studio",
            color = VantaMuted,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StreamBanner(
    streamState: StreamState,
    onClick: () -> Unit,
) {
    val health = streamState.health
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VantaPurple.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(VantaPurple),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = "LIVE",
            color = VantaPurple,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatDuration(streamState.elapsedMs),
            color = VantaText,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
        if (health != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${health.videoBitrateKbps} kbps • ${health.fps} fps",
                color = VantaCyan,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "Open Stream",
            color = VantaMuted,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VantaBottomBar(
    active: String,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(VantaBgSecondary)
            .border(1.dp, VantaBorder.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 5.dp),
        ) {
            VantaTab.values().forEach { tab ->
                val selected = tab.route == active
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(tab.route) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) VantaPurple.copy(alpha = 0.2f) else Color.Transparent,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        VantaIcon(
                            glyph = tab.glyph,
                            modifier = Modifier.size(17.dp),
                            tint = if (selected) VantaCyan else VantaMuted,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) VantaText else VantaFaint,
                        fontSize = 8.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun VantaRail(
    active: String,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(78.dp)
            .fillMaxHeight()
            .background(VantaBgSecondary.copy(alpha = 0.7f))
            .border(1.dp, VantaBorder.copy(alpha = 0.5f))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        VantaMark(size = 26.dp)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .width(38.dp)
                .height(1.dp)
                .background(VantaBorder),
        )
        Spacer(Modifier.height(4.dp))
        VantaTab.values().forEach { tab ->
            val selected = tab.route == active
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) VantaPurple.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelect(tab.route) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VantaIcon(
                    glyph = tab.glyph,
                    modifier = Modifier.size(18.dp),
                    tint = if (selected) VantaCyan else VantaMuted,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    color = if (selected) VantaText else VantaFaint,
                    fontSize = 8.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
