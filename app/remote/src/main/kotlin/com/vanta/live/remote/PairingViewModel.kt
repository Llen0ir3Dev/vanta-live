package com.vanta.live.remote

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * ViewModel for the pairing flow (host side).
 *
 * Manages:
 * - Session ID generation
 * - QR code bitmap generation
 * - PIN generation
 * - Connected guest list
 * - Connection status & errors
 */
class PairingViewModel : ViewModel() {

    /** Unique session identifier */
    var sessionId: String by mutableStateOf(UUID.randomUUID().toString().substring(0, 8).uppercase())
        private set

    /** Signaling server URL (from BuildConfig, overrideable) */
    var signalingUrl: String by mutableStateOf(BuildConfig.SIGNALING_SERVER)
        private set

    /** Generated QR code bitmap for pairing */
    var qrBitmap: Bitmap? by mutableStateOf(null)
        private set

    /** 4-digit PIN for manual entry */
    var pin: String by mutableStateOf(generatePin())
        private set

    /** List of currently connected guests */
    val connectedGuests = mutableStateListOf<GuestInfo>()

    /** Current error message (null if none) */
    var error: String? by mutableStateOf(null)
        private set

    /** Whether the host is actively waiting for guests */
    var isHosting: Boolean by mutableStateOf(false)
        private set

    /** Host peer ID for signaling */
    val hostPeerId: String = "host-${UUID.randomUUID().toString().substring(0, 8)}"

    init {
        generateQrCode()
    }

    /**
     * Regenerate session credentials (session ID, PIN, QR code).
     */
    fun regenerateSession() {
        sessionId = UUID.randomUUID().toString().substring(0, 8).uppercase()
        pin = generatePin()
        generateQrCode()
        error = null
    }

    /**
     * Start hosting - begins listening for incoming connections.
     */
    fun startHosting() {
        isHosting = true
        error = null
        // TODO: Initialize signaling client and start listening
        // RemoteCameraManager.instance.startHosting(this)
    }

    /**
     * Stop hosting and disconnect all guests.
     */
    fun stopHosting() {
        isHosting = false
        connectedGuests.clear()
        // TODO: Close all peer connections
        // RemoteCameraManager.instance.stopHosting()
    }

    /**
     * Add a guest to the connected list.
     */
    fun addGuest(guest: GuestInfo) {
        if (!connectedGuests.any { it.peerId == guest.peerId }) {
            connectedGuests.add(guest)
        }
    }

    /**
     * Update an existing guest's info.
     */
    fun updateGuest(guest: GuestInfo) {
        val index = connectedGuests.indexOfFirst { it.peerId == guest.peerId }
        if (index >= 0) {
            connectedGuests[index] = guest
        }
    }

    /**
     * Remove a guest from the connected list.
     */
    fun removeGuest(peerId: String) {
        connectedGuests.removeAll { it.peerId == peerId }
    }

    /**
     * Set error message.
     */
    fun setError(message: String) {
        error = message
    }

    /**
     * Clear error message.
     */
    fun clearError() {
        error = null
    }

    /**
     * Generate a 4-digit PIN for manual pairing.
     */
    private fun generatePin(): String {
        return (1000 + (Math.random() * 9000).toInt()).toString()
    }

    /**
     * Generate QR code bitmap encoding the pairing URI.
     * Format: vanta://join?session=SESSION_ID&signal=SIGNALING_URL&pin=PIN
     */
    private fun generateQrCode() {
        viewModelScope.launch(Dispatchers.IO) {
            val uri = buildPairingUri()
            val bitmap = generateQrBitmap(uri, 512, 512)
            qrBitmap = bitmap
        }
    }

    /**
     * Build the pairing URI for QR encoding.
     */
    private fun buildPairingUri(): String {
        val encodedSignal = signalingUrl.encodeToUtf8().let { java.net.URLEncoder.encode(it, "UTF-8") }
        return "vanta://join?session=$sessionId&signal=$encodedSignal&pin=$pin"
    }

    /**
     * Generate QR code as Bitmap.
     */
    private fun generateQrBitmap(content: String, width: Int, height: Int): Bitmap {
        val writer = MultiFormatWriter()
        val bitMatrix: BitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, width, height)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) 0xFF000000 else 0xFFFFFFFF)
            }
        }
        return bitmap
    }

    override fun onCleared() {
        stopHosting()
        super.onCleared()
    }

    companion object {
        /** Default signaling server URL (overridden by BuildConfig) */
        const val DEFAULT_SIGNALING_URL = "wss://signal.vanta.live"
    }
}