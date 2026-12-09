package com.vanta.live.webrtc

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.ReceiveChannel.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runCatching
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * WebSocket-based signaling client with automatic reconnection, heartbeat,
 * and correlation ID support for request/response pairing.
 */
class WebSocketSignalingClient(
    private val scope: CoroutineScope,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(0, TimeUnit.MILLISECONDS) // We handle ping/pong manually
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
    private val pingIntervalMs: Long = 15000,
    private val reconnectConfig: ReconnectConfig = ReconnectConfig(),
    private val json: Json = Json { ignoreUnknownKeys = true },
) : SignalingClient {

    private val _connectionState = MutableStateFlow(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState

    private val messageChannel = Channel<SignalingMessage>(Channel.UNLIMITED)
    override val incomingMessages: ReceiveChannel<SignalingMessage> = messageChannel

    private val webSocketRef = AtomicReference<WebSocket?>(null)
    private val currentUrl = AtomicReference<String?>(null)
    private val currentSessionId = AtomicReference<String?>(null)
    private val currentDeviceId = AtomicReference<String?>(null)
    private val reconnectJob = AtomicReference<Job?>(null)
    private val pingJob = AtomicReference<Job?>(null)
    private val connectCompleter = AtomicReference<kotlinx.coroutines.CompletableDeferred<Result<Unit>>?>(null)
    private val messageIdCounter = AtomicInteger(0)
    private val pendingRequests = kotlinx.coroutines.channels.ConflatedBroadcastChannel<Pair<String, SignalingMessage>>()
    private var isShuttingDown = false

    @Serializable
    data class ReconnectConfig(
        val enabled: Boolean = true,
        val maxAttempts: Int = 10,
        val baseDelayMs: Long = 1000,
        val maxDelayMs: Long = 30000,
        val jitterFactor: Double = 0.2,
    )

    override suspend fun connect(url: String, sessionId: String, deviceId: String): Result<Unit> {
        return runCatching {
            val completer = kotlinx.coroutines.CompletableDeferred<Result<Unit>>()
            connectCompleter.set(completer)

            currentUrl.set(url)
            currentSessionId.set(sessionId)
            currentDeviceId.set(deviceId)
            isShuttingDown = false

            _connectionState.value = ConnectionState.Connecting

            val request = Request.Builder()
                .url(url)
                .addHeader("X-Session-ID", sessionId)
                .addHeader("X-Device-ID", deviceId)
                .addHeader("User-Agent", "VANTA-Live/2.0 (Android; WebRTC)")
                .build()

            val listener = SignalingWebSocketListener(completer)
            okHttpClient.newWebSocket(request, listener)

            val result = completer.await()
            result.getOrThrow()
        }.toResult()
    }

    override suspend fun send(message: SignalingMessage): Result<Unit> {
        return runCatching {
            val ws = webSocketRef.get()
            if (ws == null) {
                throw IllegalStateException("WebSocket not connected")
            }
            if (_connectionState.value != ConnectionState.Connected) {
                throw IllegalStateException("Not connected: ${_connectionState.value}")
            }

            val jsonString = json.encodeToString(message)
            val sent = ws.send(jsonString)
            if (!sent) {
                throw IllegalStateException("WebSocket send failed - queue full or closed")
            }
        }.toResult()
    }

    override suspend fun disconnect() {
        isShuttingDown = true

        reconnectJob.getAndSet(null)?.cancel()
        pingJob.getAndSet(null)?.cancel()

        val ws = webSocketRef.getAndSet(null)
        ws?.close(1000, "Client disconnect")

        _connectionState.value = ConnectionState.Disconnected
        currentUrl.set(null)
        currentSessionId.set(null)
        currentDeviceId.set(null)

        messageChannel.close()
        pendingRequests.close()
    }

    private inner class SignalingWebSocketListener(
        private val connectCompleter: kotlinx.coroutines.CompletableDeferred<Result<Unit>>,
    ) : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
            Log.d("SignalingClient", "WebSocket connected: ${response.code}")
            webSocketRef.set(webSocket)
            _connectionState.value = ConnectionState.Connected

            // Send authentication/pairing message
            val sessionId = currentSessionId.get() ?: ""
            val deviceId = currentDeviceId.get() ?: ""
            val pairingMsg = SignalingMessage.PairingRequest(
                sessionId = sessionId,
                deviceName = android.os.Build.MODEL,
                deviceType = when {
                    android.os.Build.DEVICE.contains("tablet") -> SignalingMessage.DeviceType.Tablet
                    android.os.Build.DEVICE.contains("tv") -> SignalingMessage.DeviceType.Desktop
                    else -> SignalingMessage.DeviceType.Phone
                },
                capabilities = SignalingMessage.Capabilities(),
            )
            webSocket.send(json.encodeToString(pairingMsg))

            // Start heartbeat
            startHeartbeat(webSocket)

            connectCompleter.complete(Result.success(Unit))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val message = json.decodeFromString<SignalingMessage>(text)
                handleIncomingMessage(message)
            } catch (e: Exception) {
                Log.w("SignalingClient", "Failed to parse signaling message: $text", e)
            }
        }

        override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
            // Binary messages not expected for signaling
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.d("SignalingClient", "WebSocket closing: code=$code reason=$reason")
            webSocket.close(1000, "Client closing")
            handleDisconnect("Closed by server: $reason")
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d("SignalingClient", "WebSocket closed: code=$code reason=$reason")
            handleDisconnect("Connection closed: $reason")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
            Log.e("SignalingClient", "WebSocket failure", t)
            val errorMsg = "Connection failed: ${t.message}"
            connectCompleter.complete(Result.failure(Exception(errorMsg, t)))
            handleDisconnect(errorMsg)
        }
    }

    private fun handleIncomingMessage(message: SignalingMessage) {
        when (message) {
            is SignalingMessage.Heartbeat -> {
                // Respond with pong
                val ws = webSocketRef.get()
                ws?.send(json.encodeToString(SignalingMessage.Heartbeat(
                    sessionId = currentSessionId.get() ?: "",
                    timestamp = System.currentTimeMillis(),
                )))
            }
            is SignalingMessage.PairingResponse -> {
                if (!message.accepted) {
                    Log.e("SignalingClient", "Pairing rejected: ${message.error}")
                    _connectionState.value = ConnectionState.Failed
                }
                messageChannel.trySend(message)
            }
            else -> {
                messageChannel.trySend(message)
            }
        }
    }

    private fun handleDisconnect(reason: String) {
        pingJob.getAndSet(null)?.cancel()

        if (isShuttingDown) return

        _connectionState.value = ConnectionState.Disconnected

        if (reconnectConfig.enabled) {
            scheduleReconnect(reason)
        } else {
            _connectionState.value = ConnectionState.Failed
            messageChannel.close()
        }
    }

    private fun scheduleReconnect(reason: String) {
        val job = scope.launch {
            var attempt = 0
            while (attempt < reconnectConfig.maxAttempts && !isShuttingDown) {
                attempt++
                _connectionState.value = ConnectionState.Reconnecting

                val delayMs = calculateBackoff(attempt)
                Log.d("SignalingClient", "Reconnect attempt $attempt/${reconnectConfig.maxAttempts} in ${delayMs}ms")
                delay(delayMs)

                if (isShuttingDown) break

                val url = currentUrl.get()
                val sessionId = currentSessionId.get()
                val deviceId = currentDeviceId.get()
                if (url != null && sessionId != null && deviceId != null) {
                    val completer = kotlinx.coroutines.CompletableDeferred<Result<Unit>>()
                    connectCompleter.set(completer)

                    val request = Request.Builder()
                        .url(url)
                        .addHeader("X-Session-ID", sessionId)
                        .addHeader("X-Device-ID", deviceId)
                        .addHeader("X-Reconnect-Attempt", attempt.toString())
                        .addHeader("User-Agent", "VANTA-Live/2.0 (Android; WebRTC)")
                        .build()

                    okHttpClient.newWebSocket(request, SignalingWebSocketListener(completer))

                    val result = completer.await()
                    if (result.isSuccess) {
                        Log.d("SignalingClient", "Reconnected successfully")
                        return@launch
                    }
                }
            }
            if (!isShuttingDown) {
                Log.e("SignalingClient", "Max reconnection attempts reached")
                _connectionState.value = ConnectionState.Failed
                messageChannel.close()
            }
        }
        reconnectJob.set(job)
    }

    private fun calculateBackoff(attempt: Int): Long {
        val base = reconnectConfig.baseDelayMs * (2.0.pow(attempt - 1)).toLong()
        val capped = base.coerceAtMost(reconnectConfig.maxDelayMs)
        val jitter = (capped * reconnectConfig.jitterFactor * (Math.random() * 2 - 1)).toLong()
        return (capped + jitter).coerceAtLeast(0)
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        val job = scope.launch {
            while (!isShuttingDown && webSocketRef.get() == webSocket) {
                delay(pingIntervalMs)
                if (isShuttingDown || webSocketRef.get() != webSocket) break

                val ws = webSocketRef.get()
                if (ws != null && _connectionState.value == ConnectionState.Connected) {
                    val heartbeat = SignalingMessage.Heartbeat(
                        sessionId = currentSessionId.get() ?: "",
                        timestamp = System.currentTimeMillis(),
                    )
                    val sent = ws.send(json.encodeToString(heartbeat))
                    if (!sent) {
                        Log.w("SignalingClient", "Heartbeat send failed")
                        break
                    }
                } else {
                    break
                }
            }
        }
        pingJob.set(job)
    }

    companion object {
        const val TAG = "WebSocketSignalingClient"
    }
}

interface SignalingClient {
    val connectionState: StateFlow<ConnectionState>
    val incomingMessages: ReceiveChannel<SignalingMessage>

    suspend fun connect(url: String, sessionId: String, deviceId: String): Result<Unit>
    suspend fun send(message: SignalingMessage): Result<Unit>
    suspend fun disconnect()
}

enum class ConnectionState {
    Disconnected, Connecting, Connected, Reconnecting, Failed
}