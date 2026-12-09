package com.vanta.live.remote

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.vanta.live.remote.PairingHostScreen
import com.vanta.live.remote.PairingViewModel
import kotlinx.coroutines.launch

/**
 * Pairing Host Activity - Main screen for hosting remote camera sessions.
 *
 * Launch mode: singleTop (reuse existing instance)
 * Exported: true (can be launched from other apps)
 *
 * Displays:
 * - QR code for easy pairing
 * - PIN for manual entry
 * - Connected guest list with status
 * - Hosting controls
 */
class PairingHostActivity : ComponentActivity() {

    private const val TAG = "PairingHostActivity"

    private val viewModel: PairingViewModel by lazy { PairingViewModel() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            com.vanta.live.remote.VantaLiveRemoteTheme {
                PairingHostScreen(
                    viewModel = viewModel,
                    onClose = { finish() },
                )
            }
        }

        // Auto-start hosting if launched with intent flag
        if (intent.getBooleanExtra("autoStartHosting", false)) {
            lifecycleScope.launch {
                viewModel.startHosting()
            }
        }

        Log.d(TAG, "Host activity created, sessionId=${viewModel.sessionId}")
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        // Handle restart with new session
        if (intent.getBooleanExtra("newSession", false)) {
            viewModel.regenerateSession()
        }
    }

    override fun onDestroy() {
        // Stop hosting when activity is destroyed
        viewModel.stopHosting()
        super.onDestroy()
        Log.d(TAG, "Host activity destroyed")
    }

    companion object {
        /**
         * Create intent to launch host pairing screen.
         */
        fun createIntent(
            context: android.content.Context,
            autoStartHosting: Boolean = true,
            newSession: Boolean = false,
        ): android.content.Intent {
            return android.content.Intent(context, PairingHostActivity::class.java).apply {
                putExtra("autoStartHosting", autoStartHosting)
                putExtra("newSession", newSession)
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                    android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
    }
}