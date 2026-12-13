package com.vanta.live.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vanta.live.VantaApplication
import com.vanta.live.auth.ApiResult
import com.vanta.live.auth.AuthState
import com.vanta.live.auth.CreatedBroadcast
import com.vanta.live.auth.AuthViewModel
import com.vanta.live.auth.StreamAspect
import com.vanta.live.ui.components.VantaMark
import com.vanta.live.ui.live.LiveControlScreen
import com.vanta.live.ui.live.NewLivestreamScreen
import com.vanta.live.ui.live.StudioLiveScreen
import com.vanta.live.ui.login.LoginScreen
import com.vanta.live.ui.navigation.VantaNavBar
import com.vanta.live.ui.profile.ProfileScreen
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay
import kotlinx.coroutines.launch

/**
 * VANTA Live V2 shell.
 *
 * Authentication gates the application; once a channel is connected the three
 * primary destinations (Settings, Profile, Scenes) live in a swipeable pager
 * with a persistent text navigation bar. Scene editing and the livestream
 * workflow open as full-screen routes on top of the pager.
 */
@Composable
fun VantaApp() {
    val app = LocalContext.current.applicationContext as VantaApplication
    val authVm: AuthViewModel = viewModel()
    val studioVm: StudioViewModel = viewModel()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by app.container.settingsStore.settings.collectAsStateWithLifecycle()
    val authState by authVm.authState.collectAsStateWithLifecycle()
    val dashboard by authVm.dashboard.collectAsStateWithLifecycle()
    val project by studioVm.project.collectAsStateWithLifecycle()

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        authVm.onSignInResult(result.data)
    }

    AnimatedContent(
        targetState = authState,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "auth-gate",
        modifier = Modifier.fillMaxSize(),
    ) { state ->
        when (state) {
            AuthState.Initializing -> StartupScreen()
            AuthState.SignedOut -> LoginScreen(
                state = state,
                onSignIn = { runCatching { signInLauncher.launch(authVm.signInIntent()) } },
                onRetry = { runCatching { signInLauncher.launch(authVm.signInIntent()) } },
            )
            is AuthState.Error -> LoginScreen(
                state = state,
                onSignIn = { runCatching { signInLauncher.launch(authVm.signInIntent()) } },
                onRetry = { runCatching { signInLauncher.launch(authVm.signInIntent()) } },
            )
            is AuthState.SignedIn -> ConnectedShell(
                authVm = authVm,
                studioVm = studioVm,
                profile = state.profile,
                dashboard = dashboard,
                settingsStore = app.container.settingsStore,
                snackbarHostState = snackbarHostState,
                onSignOut = {
                    authVm.signOut()
                    scope.launch { snackbarHostState.showSnackbar("Signed out of YouTube.") }
                },
            )
        }
    }
}

@Composable
private fun ConnectedShell(
    authVm: AuthViewModel,
    studioVm: StudioViewModel,
    profile: com.vanta.live.auth.ChannelProfile?,
    dashboard: com.vanta.live.auth.DashboardState,
    settingsStore: com.vanta.live.data.SettingsStore,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit,
) {
    val colors = Vanta.colors
    val scope = rememberCoroutineScope()

    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val project by studioVm.project.collectAsStateWithLifecycle()

    var destination by rememberSaveable { mutableStateOf(VantaDestination.default) }
    val pagerState = rememberPagerState(
        initialPage = VantaDestination.default.ordinal,
        pageCount = { VantaDestination.entries.size },
    )

    // Full-screen routes on top of the pager: "editor", "new_live", "control", "studio_live".
    var route by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }
    var aspect by rememberSaveable { mutableStateOf(settings.preferredAspect) }

    var creating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<CreatedBroadcast?>(null) }
    var ending by remember { mutableStateOf(false) }
    var endError by remember { mutableStateOf<String?>(null) }
    var liveRoute by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        authVm.refreshDashboard()
    }

    LaunchedEffect(pagerState.currentPage) {
        val target = VantaDestination.entries[pagerState.currentPage]
        if (destination != target) destination = target
    }
    LaunchedEffect(destination) {
        if (pagerState.currentPage != destination.ordinal) {
            pagerState.animateScrollToPage(destination.ordinal)
        }
    }

    fun openNewLivestream() {
        createError = null
        created = null
        endError = null
        route = "new_live"
    }

    fun openStudioLive() {
        liveRoute = "studio_live"
    }

    fun endBroadcast() {
        val broadcast = created ?: return
        ending = true
        endError = null
        scope.launch {
            when (val result = authVm.youtube.endBroadcast(broadcast.broadcastId)) {
                is ApiResult.Success -> {
                    snackbarHostState.showSnackbar("Broadcast ended on YouTube.")
                    created = null
                    route = null
                    authVm.refreshDashboard()
                }
                is ApiResult.Failure -> endError = result.message
            }
            ending = false
        }
    }

    BackHandler(enabled = route != null) {
        route = null
        endError = null
        createError = null
    }
    BackHandler(enabled = liveRoute != null) {
        liveRoute = null
    }
    BackHandler(enabled = route == null && liveRoute == null && destination != VantaDestination.default) {
        destination = VantaDestination.default
    }

    if (route != null) {
        val currentRoute = route
        when (currentRoute) {
            "editor" -> SceneEditorScreen(
                vm = studioVm,
                aspect = aspect,
                onAspectChange = { aspect = it },
                selectedSourceId = selectedSourceId,
                onSelectSource = { selectedSourceId = it },
                onBack = { route = null },
            )
            "licenses" -> LicensesScreen(onBack = { route = null })
            "privacy" -> PrivacyScreen(onBack = { route = null })
            "new_live" -> NewLivestreamScreen(
                scenes = project.scenes,
                activeSceneId = project.activeSceneId,
                defaultPrivacy = settings.defaultPrivacy,
                defaultAspect = aspect,
                creating = creating,
                error = createError,
                onBack = { route = null },
                onCreate = { draft ->
                    creating = true
                    createError = null
                    scope.launch {
                        when (val result = authVm.youtube.createBroadcast(draft)) {
                            is ApiResult.Success -> {
                                created = result.value
                                route = "control"
                            }
                            is ApiResult.Failure -> createError = result.message
                        }
                        creating = false
                    }
                },
            )
            "control" -> {
                val broadcast = created
                if (broadcast == null) {
                    LaunchedEffect(Unit) { route = null }
                } else {
                    LiveControlScreen(
                        broadcast = broadcast,
                        ending = ending,
                        endError = endError,
                        onEnd = { endBroadcast() },
                        onBack = { route = null },
                    )
                }
            }
        }
        return
    }

    if (liveRoute != null) {
        StudioLiveScreen(
            studioVm = studioVm,
            authVm = authVm,
            project = project,
            settings = settings,
            onBack = { liveRoute = null },
            onNewLivestream = { openNewLivestream() },
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            VantaNavBar(
                selected = destination,
                onSelect = { target -> destination = target },
                modifier = Modifier.background(colors.background),
            )
        },
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            beyondViewportPageCount = 1,
            userScrollEnabled = true,
            key = { VantaDestination.entries[it].name },
        ) { page ->
            when (VantaDestination.entries[page]) {
                VantaDestination.PROFILE -> ProfileScreen(
                    profile = profile,
                    dashboard = dashboard,
                    isRefreshing = dashboard.loading,
                    onNewLivestream = { openNewLivestream() },
                    onRetry = { authVm.refreshDashboard() },
                    onSignOut = onSignOut,
                )
                VantaDestination.SCENES -> ScenesScreen(
                    vm = studioVm,
                    aspect = aspect,
                    onAspectChange = {
                        aspect = it
                        settingsStore.update { current -> current.copy(preferredAspect = it) }
                    },
                    onEditScene = { sceneId ->
                        studioVm.setActiveScene(sceneId)
                        selectedSourceId = null
                        route = "editor"
                    },
                    onSelectSource = { selectedSourceId = it },
                )
                VantaDestination.STUDIO -> StudioLiveScreen(
                    studioVm = studioVm,
                    authVm = authVm,
                    project = project,
                    settings = settings,
                    onBack = {},
                    onNewLivestream = { openNewLivestream() },
                )
                VantaDestination.SETTINGS -> SettingsScreen(
                    settingsStore = settingsStore,
                    profile = profile,
                    onSignOut = onSignOut,
                    onOpenLicenses = { route = "licenses" },
                    onOpenPrivacy = { route = "privacy" },
                )
            }
        }
    }
}

@Composable
private fun StartupScreen() {
    val colors = Vanta.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        VantaMark(size = 72.dp)
        Text(
            text = "VANTA LIVE",
            style = VantaDisplay.title.copy(letterSpacing = 3.sp),
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        CircularProgressIndicator(
            modifier = Modifier
                .padding(top = 24.dp)
                .size(20.dp),
            color = colors.accent,
            strokeWidth = 2.dp,
        )
    }
}
