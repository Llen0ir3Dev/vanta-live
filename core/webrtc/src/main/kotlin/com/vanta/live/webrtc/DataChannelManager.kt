package com.vanta.live.webrtc

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.DataChannel

class DataChannelManager(
    private val scope: CoroutineScope,
) {

    private var dataChannel: DataChannel? = null
    private val _state = MutableStateFlow(DataChannelState.Disconnected)
    val state: StateFlow<DataChannelState> = _state

    private val incomingCommands = Channel<ControlCommand>(32)
    val commands: kotlinx.coroutines.channels.ReceiveChannel<ControlCommand> = incomingCommands

    fun setDataChannel(channel: DataChannel) {
        dataChannel = channel
        channel.registerObserver(object : DataChannel.Observer() {
            override fun onStateChange() {
                _state.value = when (channel.state()) {
                    DataChannel.State.OPEN -> DataChannelState.Connected
                    DataChannel.State.CONNECTING -> DataChannelState.Connecting
                    DataChannel.State.CLOSING -> DataChannelState.Disconnecting
                    else -> DataChannelState.Disconnected
                }
            }
            override fun onMessage(buffer: DataChannel.Buffer) {
                val json = String(buffer.data.array())
                kotlinx.serialization.json.Json.decodeFromString<ControlCommand>(json)
                    .let { incomingCommands.trySend(it) }
            }
        })
    }

    suspend fun sendCommand(command: ControlCommand): Result<Unit> = kotlinx.coroutines.runCatching {
        val json = kotlinx.serialization.json.Json.encodeToString(command)
        dataChannel?.send(DataChannel.Buffer(java.nio.ByteBuffer.wrap(json.toByteArray()), false))
    }.toResult()

    fun handleControl(msg: SignalingMessage.ControlMessage) {
        val command = ControlCommand(
            action = msg.action,
            payload = msg.payload,
            timestampMs = System.currentTimeMillis(),
        )
        incomingCommands.trySend(command)
    }

    suspend fun shutdown() {
        dataChannel?.close()
        incomingCommands.close()
    }

    enum class DataChannelState { Disconnected, Connecting, Connected, Disconnecting }

    @Serializable
    data class ControlCommand(
        val action: SignalingProtocol.ControlAction,
        val payload: String?,
        val timestampMs: Long,
        val correlationId: String = java.util.UUID.randomUUID().toString(),
    )
}

class CameraController(private val dataChannelManager: DataChannelManager) {

    suspend fun switchCamera(cameraId: String = "back"): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = SignalingProtocol.ControlAction.SwitchCamera,
            payload = cameraId,
        ))

    suspend fun setZoom(zoom: Float): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = SignalingProtocol.ControlAction.SetZoom,
            payload = zoom.toString(),
        ))

    suspend fun setFocus(x: Float, y: Float): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = SignalingProtocol.ControlAction.SetFocus,
            payload = "$x,$y",
        ))

    suspend fun toggleTorch(enabled: Boolean): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = if (enabled) SignalingProtocol.ControlAction.ToggleTorch else SignalingProtocol.ControlAction.ToggleTorch,
            payload = enabled.toString(),
        ))

    suspend fun muteAudio(): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = SignalingProtocol.ControlAction.MuteAudio,
            payload = null,
        ))

    suspend fun unmuteAudio(): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = SignalingProtocol.ControlAction.UnmuteAudio,
            payload = null,
        ))

    suspend fun disconnect(): Result<Unit> =
        dataChannelManager.sendCommand(DataChannelManager.ControlCommand(
            action = SignalingProtocol.ControlAction.Disconnect,
            payload = null,
        ))
}