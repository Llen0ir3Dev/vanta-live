package com.vanta.live.remote

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.vanta.live.remote.PairingGuestScreen
import com.vanta.live.remote.PairingGuestViewModel
import kotlinx.coroutines.launch

/**
 * Guest Mode Activity - Entry point for remote camera guests.
 *
 * Launch modes:
 * - singleInstance: Only one instance exists, handles all deep links
 * - Intent filters: vanta://join and vanta.remote.JOIN
 *
 * Handles:
 * - Deep link parsing (vanta://join?session=...&pin=...)
 * - Camera/microphone permission requests
 * - PairingGuestScreen UI
 * - Connection to host session
 */
class GuestModeActivity : ComponentActivity() {

    private const val TAG = "GuestModeActivity"

    private val viewModel: PairingGuestViewModel by lazy { PairingGuestViewModel() }

    // Permission request launcher
    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (!allGranted) {
            Log.w(TAG, "Some permissions denied: $permissions")
            // Show rationale or disable camera features
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            com.vanta.live.remote.VantaLiveRemoteTheme {
                PairingGuestScreen(
                    viewModel = viewModel,
                    onJoinSuccess = { source ->
                        onGuestConnected(source)
                    },
                    onClose = { finish() },
                )
            }
        }

        // Handle incoming intent (deep link)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * Parse incoming intent for session join parameters.
     */
    private fun handleIntent(intent: Intent) {
        val data = intent.data
        val action = intent.action

        when {
            data != null && data.scheme == "vanta" && data.host == "join" -> {
                // vanta://join?session=...&pin=...&signal=...
                viewModel.setSessionFromUri(data)
                Log.d(TAG, "Deep link received: session=${data.getQueryParameter("session")}")
            }
            action == "vanta.remote.JOIN" -> {
                // Custom action with extras
                val sessionId = intent.getStringExtra("sessionId")
                val pin = intent.getStringExtra("pin")
                val signalingUrl = intent.getStringExtra("signalingUrl")
                if (sessionId != null) {
                    viewModel.sessionId = sessionId
                }
                Log.d(TAG, "JOIN action received: session=$sessionId")
            }
            else -> {
                Log.d(TAG, "No join parameters in intent")
            }
        }

        // Request permissions if not already granted
        requestPermissionsIfNeeded()
    }

    /**
     * Request camera and microphone permissions.
     */
    private fun requestPermissionsIfNeeded() {
        val permissions = mutableListOf<String>()

        if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissions.add(android.Manifest.permission.CAMERA)
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissions.add(android.Manifest.permission.RECORD_AUDIO)
        }

        if (permissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(permissions.toTypedArray())
        }
    }

    /**
     * Called when guest successfully connects to host.
     */
    private fun onGuestConnected(source: RemoteCameraSource) {
        Log.d(TAG, "Guest connected: ${source.peerId}")
        // Keep activity alive while streaming
        // Could start a foreground service for background streaming
    }

    override fun onDestroy() {
        // Clean up on activity destroy
        lifecycleScope.launch {
            // TODO: Disconnect from session
        }
        super.onDestroy()
    }

    companion object {
        /**
         * Create intent to launch guest mode with session parameters.
         */
        fun createIntent(
            context: android.content.Context,
            sessionId: String,
            pin: String? = null,
            signalingUrl: String? = null,
        ): Intent {
            return Intent(context, GuestModeActivity::class.java).apply {
                action = "vanta.remote.JOIN"
                putExtra("sessionId", sessionId)
                pin?.let { putExtra("pin", it) }
                signalingUrl?.let { putExtra("signalingUrl", it) }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }

        /**
         * Create intent from vanta://join URI.
         */
        fun createIntentFromUri(context: android.content.Context, uri: Uri): Intent {
            return Intent(context, GuestModeActivity::class.java).apply {
                data = uri
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
    }
}