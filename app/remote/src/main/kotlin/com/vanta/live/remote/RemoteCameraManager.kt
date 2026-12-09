package com.vanta.live.remote

import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.vanta.live.webrtc.IceServer
import com.vanta.live.webrtc.PeerConnectionConfig
import com.vanta.live.webrtc.PeerConnectionManager
import com.vanta.live.webrtc.PeerConnectionState
import com.vanta.live.webrtc.SignalingClient
import com.vanta.live.webrtc.SignalingProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Manages WebRTC peer connections for remote camera sources.
 *
 * Acts as the central coordinator between:
 * - PairingViewModel (host side: listens for incoming connections)
 * - GuestModeActivity (guest side: initiates connection to host)
 * - Scene Editor (consumes RemoteCameraSource for rendering)
 *
 * Each connected guest gets a dedicated PeerConnectionManager.
 */
class RemoteCameraManager(
    private val context: Context,
    private val signalingClient: SignalingClient,
) {

    companion object {
        private const val TAG = "RemoteCameraManager"
        @Volatile private var INSTANCE: RemoteCameraManager? = null

        /** Get or create the singleton instance. */
        fun getInstance(context: Context, signalingClient: SignalingClient): RemoteCameraManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RemoteCameraManager(context.applicationContext, signalingClient).also { INSTANCE = it }
            }
        }

        /** Reset singleton (for testing or session restart). */
        fun reset() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }

    /** Host peer ID for this session */
    private val hostPeerId = "host-${java.util.UUID.randomUUID().toString().substring(0, 8)}"

    /** Active peer connections by remote peer ID */
    private val peerConnections = ConcurrentHashMap<String, PeerConnectionManager>()

    /** Remote camera sources exposed to Scene Editor */
    private val remoteSources = CopyOnWriteArrayList<RemoteCameraSource>()

    /** Current hosting state */
    private val _isHosting = MutableStateFlow(false)
    val isHosting: StateFlow<Boolean> = _isHosting

    /** Aggregated connection states for all peers */
    private val _peerStates = MutableStateFlow<Map<String, PeerConnectionState>>(emptyMap())
    val peerStates: StateFlow<Map<String, PeerConnectionState>> = _peerStates

    /** Error flow for UI */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** Coroutine scope for manager operations */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Start hosting - listen for incoming pairing requests.
     */
    fun startHosting(viewModel: PairingViewModel) {
        if (_isHosting.value) return

        _isHosting.value = true
        _error.value = null

        scope.launch {
            try {
                // Register as host on signaling server
                signalingClient.connect()
                signalingClient.registerHost(hostPeerId)

                // Listen for incoming pairing requests
                signalingClient.incomingMessages
                    .filter { it is SignalingProtocol.PairingRequest }
                    .collect { message ->
                        val request = message as SignalingProtocol.PairingRequest
                        handlePairingRequest(request, viewModel)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start hosting", e)
                _error.value = "Failed to start hosting: ${e.message}"
                _isHosting.value = false
            }
        }
    }

    /**
     * Stop hosting and close all connections.
     */
    fun stopHosting() {
        if (!_isHosting.value) return

        scope.launch {
            peerConnections.values.forEach { it.close() }
            peerConnections.clear()
            remoteSources.clear()
            _peerStates.value = emptyMap()
            signalingClient.disconnect()
            _isHosting.value = false
        }
    }

    /**
     * Handle incoming pairing request from a guest.
     */
    private suspend fun handlePairingRequest(
        request: SignalingProtocol.PairingRequest,
        viewModel: PairingViewModel
    ) {
        val guestPeerId = request.fromPeerId

        // Check if already connected
        if (peerConnections.containsKey(guestPeerId)) {
            return
        }

        // Create peer connection for this guest
        val config = PeerConnectionConfig(
            localPeerId = hostPeerId,
            remotePeerId = guestPeerId,
            iceServers = request.capabilities.let { capabilities ->
                // Use ICE servers from request or defaults
                if (capabilities.preferredCodecs.isNotEmpty()) {
                    PeerConnectionConfig.defaultIceServers()
                } else {
                    PeerConnectionConfig.defaultIceServers()
                }
            }
        )

        val manager = PeerConnectionManager(context, config, signalingClient)
        peerConnections[guestPeerId] = manager

        // Initialize and create answer
        manager.initialize()
        val answerResult = manager.createAnswer()

        answerResult.onSuccess { answer ->
            // Send answer back to guest
            signalingClient.send(SignalingProtocol.Answer(
                correlationId = request.correlationId,
                sdp = answer.sdp,
                fromPeerId = hostPeerId,
                toPeerId = guestPeerId,
            ))

            // Create remote source for Scene Editor
            val source = RemoteCameraSource(
                peerId = guestPeerId,
                name = "Guest ${remoteSources.size + 1}",
                manager = manager,
            )
            remoteSources.add(source)

            // Update guest list in ViewModel
            viewModel.addGuest(GuestInfo(
                peerId = guestPeerId,
                name = source.name,
                connectionState = GuestInfo.ConnectionState.CONNECTING,
            ))

            // Monitor connection state
            scope.launch {
                manager.connectionState
                    .distinctUntilChanged()
                    .collect { state ->
                        updatePeerState(guestPeerId, state)
                        viewModel.updateGuest(GuestInfo(
                            peerId = guestPeerId,
                            name = source.name,
                            cameraTrack = manager.videoTracks.firstOrNull(),
                            connectionState = mapConnectionState(state),
                        ))
                    }
            }
        }.onFailure { e ->
            Log.e(TAG, "Failed to create answer for $guestPeerId", e)
            peerConnections.remove(guestPeerId)
            signalingClient.send(SignalingProtocol.PairingResponse(
                correlationId = request.correlationId,
                accepted = false,
                peerId = hostPeerId,
                reason = "Failed to create answer: ${e.message}",
            ))
        }
    }

    /**
     * Join a session as a guest (camera provider).
     */
    suspend fun joinAsGuest(
        sessionId: String,
        signalingUrl: String,
        pin: String,
        onConnected: (RemoteCameraSource) -> Unit,
        onError: (String) -> Unit
    ) {
        scope.launch {
            try {
                signalingClient.connect(signalingUrl)
                signalingClient.registerGuest(sessionId, pin)

                // Wait for pairing response
                val response = signalingClient.incomingMessages
                    .filter { it is SignalingProtocol.PairingResponse }
                    .firstOrNull()

                response?.let { msg ->
                    val pairingResponse = msg as SignalingProtocol.PairingResponse
                    if (!pairingResponse.accepted) {
                        onError(pairingResponse.reason ?: "Pairing rejected")
                        return@launch
                    }

                    // Create peer connection to host
                    val config = PeerConnectionConfig(
                        localPeerId = pairingResponse.peerId ?: "guest-${java.util.UUID.randomUUID().toString().substring(0, 8)}",
                        remotePeerId = hostPeerId,
                        iceServers = pairingResponse.iceServers.ifEmpty { PeerConnectionConfig.defaultIceServers() }
                    )

                    val manager = PeerConnectionManager(context, config, signalingClient)
                    peerConnections[hostPeerId] = manager

                    manager.initialize()
                    val offerResult = manager.createOffer()

                    offerResult.onSuccess { offer ->
                        signalingClient.send(SignalingProtocol.Offer(
                            correlationId = pairingResponse.correlationId,
                            sdp = offer.sdp,
                            fromPeerId = config.localPeerId,
                            toPeerId = hostPeerId,
                        ))

                        val source = RemoteCameraSource(
                            peerId = config.localPeerId,
                            name = "My Camera",
                            manager = manager,
                        )
                        remoteSources.add(source)

                        onConnected(source)
                    }.onFailure { e ->
                        onError("Failed to create offer: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to join as guest", e)
                onError("Connection failed: ${e.message}")
            }
        }
    }

    /**
     * Get all remote camera sources for Scene Editor.
     */
    fun getRemoteSources(): List<RemoteCameraSource> = remoteSources.toList()

    /**
     * Get a specific remote source by peer ID.
     */
    fun getSource(peerId: String): RemoteCameraSource? = remoteSources.find { it.peerId == peerId }

    /**
     * Remove a remote source (guest disconnected).
     */
    fun removeSource(peerId: String) {
        peerConnections.remove(peerId)?.close()
        remoteSources.removeAll { it.peerId == peerId }
        _peerStates.value = _peerStates.value - peerId
    }

    /**
     * Send camera control message to a specific guest.
     */
    fun sendControlMessage(peerId: String, message: ByteArray): Boolean {
        return peerConnections[peerId]?.sendControlMessage(message) ?: false
    }

    /** Broadcast camera control to all connected guests. */
    fun broadcastControlMessage(message: ByteArray) {
        peerConnections.values.forEach { it.sendControlMessage(message) }
    }

    /** Attach lifecycle observer for automatic cleanup. */
    fun attachLifecycle(owner: LifecycleOwner) {
        owner.lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                close()
            }
        })
    }

    /** Close all connections and release resources. */
    fun close() {
        scope.coroutineContext.cancelChildren()
        peerConnections.values.forEach { it.close() }
        peerConnections.clear()
        remoteSources.clear()
        signalingClient.disconnect()
        _isHosting.value = false
    }

    private fun updatePeerState(peerId: String, state: PeerConnectionState) {
        _peerStates.value = _peerStates.value + (peerId to state)
    }

    private fun mapConnectionState(state: PeerConnectionState): GuestInfo.ConnectionState {
        return when (state) {
            PeerConnectionState.New -> GuestInfo.ConnectionState.CONNECTING
            PeerConnectionState.Connecting -> GuestInfo.ConnectionState.CONNECTING
            PeerConnectionState.Connected -> GuestInfo.ConnectionState.CONNECTED
            PeerConnectionState.Disconnected -> GuestInfo.ConnectionState.DISCONNECTED(state.reason)
            PeerConnectionState.Failed -> GuestInfo.ConnectionState.FAILED(state.error)
            PeerConnectionState.Closed -> GuestInfo.ConnectionState.CLOSED
        }
    }
}

/**
 * Represents a remote camera source that can be added to a scene.
 *
 * Wraps a PeerConnectionManager and exposes video frames via VideoSink interface.
 */
class RemoteCameraSource(
    val peerId: String,
    var name: String,
    val manager: PeerConnectionManager,
) {

    /** Current connection state */
    val connectionState: StateFlow<PeerConnectionState> = manager.connectionState

    /** Incoming video tracks */
    val videoTracks = manager.videoTracksFlow

    /** ICE connection state */
    val iceConnectionState = manager.iceConnectionState

    /** Register a video sink to receive frames */
    fun addSink(sink: com.vanta.live.webrtc.VideoSink): Boolean = manager.addSink(sink)

    /** Remove a video sink */
    fun removeSink(sink: com.vanta.live.webrtc.VideoSink) = manager.removeSink(sink)

    /** Send camera control command to this peer */
    fun sendControl(message: ByteArray): Boolean = manager.sendControlMessage(message)

    /** Close this source */
    fun close() {
        manager.close()
    }
}