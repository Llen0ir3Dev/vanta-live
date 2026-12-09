package com.vanta.live.webrtc

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.*

class PeerConnectionManager(
    private val context: android.content.Context,
    private val config: PeerConnectionConfig,
    private val signaling: SignalingClient,
    private val scope: CoroutineScope,
) {

    private val factory: PeerConnectionFactory = initializeFactory()
    private var peerConnection: PeerConnection? = null
    private var localVideoTrack: VideoTrack? = null
    private var localAudioTrack: AudioTrack? = null

    private val _connectionState = MutableStateFlow(PeerConnectionState.New)
    val connectionState: StateFlow<PeerConnectionState> = _connectionState

    private val _iceConnectionState = MutableStateFlow(IceConnectionState.New)
    val iceConnectionState: StateFlow<IceConnectionState> = _iceConnectionState

    val dataChannelManager = DataChannelManager()

    private val videoSinks = mutableListOf<VideoSink>()
    private val statsChannel = Channel<RtcStatsReport>(32)

    @Serializable
    data class PeerConnectionConfig(
        val localPeerId: String,
        val remotePeerId: String,
        val iceServers: List<IceServer> = listOf(
            IceServer("stun:stun.l.google.com:19302"),
            IceServer("stun:stun1.l.google.com:19302"),
        ),
        val videoCodec: VideoCodec = VideoCodec.H264,
        val audioCodec: AudioCodec = AudioCodec.OPUS,
        val maxBitrateKbps: Int = 5000,
        val enableDtlsSrtp: Boolean = true,
    ) {
        @Serializable
        enum class VideoCodec { H264, VP8, VP9, AV1 }
        @Serializable
        enum class AudioCodec { OPUS, ISAC, G722 }
    }

    init {
        observeSignaling()
    }

    private fun initializeFactory(): PeerConnectionFactory {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .setEnableInternalTracer(true)
                .createInitializationOptions()
        )
        return PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory())
            .setVideoDecoderFactory(DefaultVideoDecoderFactory())
            .setAudioEncoderFactory(JavaAudioEncoderFactory())
            .setAudioDecoderFactory(JavaAudioDecoderFactory())
            .createPeerConnectionFactory()
    }

    suspend fun initialize(): Result<Unit> = TODO("""
        1. Create PeerConnection with RTCConfiguration (iceServers, bundlePolicy, rtcpMuxPolicy)
        2. Set observers: onIceCandidate, onConnectionChange, onTrack, onDataChannel
        3. Create data channel for camera control
        4. Create local video/audio tracks if host
        5. Return success
        """)

    suspend fun createOffer(): Result<SessionDescription> = TODO("""
        1. Create RTCOfferOptions (offerToReceiveAudio/Video = true for viewer)
        2. peerConnection.createOffer(observer, options)
        3. Set local description
        4. Return SessionDescription
        """)

    suspend fun setRemoteDescription(desc: SessionDescription): Result<Unit> = TODO("""
        peerConnection.setRemoteDescription(observer, desc)
        If offer, create answer and set local
        """)

    suspend fun addIceCandidate(candidate: org.webrtc.IceCandidate): Result<Unit> = TODO("""
        peerConnection.addIceCandidate(candidate)
        """)

    fun addSink(sink: VideoSink) {
        videoSinks.add(sink)
        localVideoTrack?.addSink(sink as VideoSink)
    }

    fun removeSink(sink: VideoSink) {
        videoSinks.remove(sink)
        localVideoTrack?.removeSink(sink as VideoSink)
    }

    fun getStats(): Channel<RtcStatsReport> = statsChannel

    private fun observeSignaling() {
        scope.launch {
            signaling.incomingMessages.consumeEach { msg ->
                when (msg) {
                    is SignalingMessage.Offer -> handleOffer(msg)
                    is SignalingMessage.Answer -> handleAnswer(msg)
                    is SignalingMessage.IceCandidate -> handleIceCandidate(msg)
                    is SignalingMessage.ControlMessage -> dataChannelManager.handleControl(msg)
                }
            }
        }
    }

    private fun handleOffer(msg: SignalingMessage.Offer) = TODO("Set remote offer, create answer")
    private fun handleAnswer(msg: SignalingMessage.Answer) = TODO("Set remote answer")
    private fun handleIceCandidate(msg: SignalingMessage.IceCandidate) = TODO("Add ICE candidate")

    suspend fun shutdown() {
        videoSinks.forEach { localVideoTrack?.removeSink(it as VideoSink) }
        peerConnection?.close()
        factory.dispose()
    }

    companion object {
        @JvmStatic
        fun getDefaultConfig(localPeerId: String, remotePeerId: String): PeerConnectionConfig =
            PeerConnectionConfig(localPeerId = localPeerId, remotePeerId = remotePeerId)
    }
}