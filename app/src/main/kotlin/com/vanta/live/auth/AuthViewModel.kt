package com.vanta.live.auth

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

/**
 * Authentication and YouTube dashboard state shared by the shell and live flow.
 *
 * Token retrieval is exposed through [accessToken]; no token is ever persisted
 * or logged. All network failures are mapped to user-facing strings.
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = GoogleAuthController(application)
    private val apiClient = YouTubeApiClient(controller, application.filesDir)
    private val repository = YouTubeRepository(apiClient)

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initializing)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    val dashboard: StateFlow<DashboardState> = repository.dashboard

    val youtube: YouTubeService = apiClient

    private var restoreJob: Job? = null
    private var signedInRefreshJob: Job? = null

    init {
        restoreJob = restoreAccount()
    }

    fun signInIntent(): Intent = controller.signInIntent()

    fun onSignInResult(data: Intent?) {
        restoreJob?.cancel()
        restoreJob = null
        viewModelScope.launch {
            when (val result = controller.handleSignInResult(data)) {
                is GoogleAuthController.SignInResult.Success -> {
                    val stored = controller.storedAccount
                    _authState.value = AuthState.SignedIn(
                        accountName = accountLabel(
                            storedDisplayName = stored?.displayName,
                            storedEmail = stored?.email,
                            fallbackDisplayName = result.account.displayName,
                            fallbackEmail = result.account.email,
                        ),
                        profile = null,
                    )
                    refreshSignedInData()
                }

                is GoogleAuthController.SignInResult.Cancelled -> {
                    _authState.value = AuthState.Error(
                        message = "Sign-in was cancelled. Tap sign in to try again.",
                        retryable = true,
                    )
                }

                is GoogleAuthController.SignInResult.Failure -> {
                    _authState.value = AuthState.Error(
                        message = result.message,
                        retryable = result.retryable,
                    )
                }
            }
        }
    }

    fun signOut() {
        restoreJob?.cancel()
        restoreJob = null
        signedInRefreshJob?.cancel()
        signedInRefreshJob = null
        controller.clearLocalAccount()
        repository.clear()
        _authState.value = AuthState.SignedOut
        viewModelScope.launch { controller.signOut() }
    }

    fun refreshDashboard() {
        if (_authState.value !is AuthState.SignedIn) {
            repository.setError("Sign in to load your YouTube history and stats.")
            return
        }
        viewModelScope.launch { repository.refresh() }
    }

    suspend fun accessToken(forceRefresh: Boolean = false): String? =
        controller.accessToken(forceRefresh)

    override fun onCleared() {
        restoreJob?.cancel()
        signedInRefreshJob?.cancel()
        apiClient.close()
        super.onCleared()
    }

    private fun restoreAccount(): Job = viewModelScope.launch {
        val account = controller.lastSignedInAccount()
        if (account == null) {
            _authState.value = AuthState.SignedOut
            return@launch
        }
        val stored = controller.storedAccount
        _authState.value = AuthState.SignedIn(
            accountName = accountLabel(
                storedDisplayName = stored?.displayName,
                storedEmail = stored?.email,
                fallbackDisplayName = account.displayName,
                fallbackEmail = account.email,
            ),
            profile = null,
        )
        refreshSignedInData()
    }

    private fun refreshSignedInData() {
        signedInRefreshJob?.cancel()
        signedInRefreshJob = viewModelScope.launch {
            supervisorScope {
                val profile = async { youtube.channelProfile() }
                val dashboardRefresh = async { repository.refresh() }
                applyProfile(profile.await())
                dashboardRefresh.await()
            }
        }
    }

    private fun applyProfile(result: ApiResult<ChannelProfile>) {
        when (result) {
            is ApiResult.Success -> {
                controller.updateChannelId(result.value.id)
                _authState.update { state ->
                    if (state is AuthState.SignedIn) {
                        state.copy(profile = result.value, profileError = null)
                    } else {
                        state
                    }
                }
            }

            is ApiResult.Failure -> {
                _authState.update { state ->
                    if (state is AuthState.SignedIn) {
                        state.copy(profileError = result.message)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun accountLabel(
        storedDisplayName: String?,
        storedEmail: String?,
        fallbackDisplayName: String?,
        fallbackEmail: String?,
    ): String = storedDisplayName?.takeIf { it.isNotBlank() }
        ?: fallbackDisplayName?.takeIf { it.isNotBlank() }
        ?: storedEmail?.takeIf { it.isNotBlank() }
        ?: fallbackEmail?.takeIf { it.isNotBlank() }
        ?: "Google account"
}
