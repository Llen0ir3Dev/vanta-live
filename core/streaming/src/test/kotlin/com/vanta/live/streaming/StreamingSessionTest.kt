package com.vanta.live.streaming

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class StreamingSessionTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fakeClock = FakeClock()
    private var videoChannel: Channel<EncodedFrame>? = null
    private var audioChannel: Channel<EncodedFrame>? = null

    @Before
    fun setup() {
        videoChannel = Channel(10)
        audioChannel = Channel(10)
    }

    @Test
    fun `session starts in IDLE state`() = runTest {
        val session = createSession()
        assertEquals(SessionState.IDLE, session.sessionState.first())
        session.release()
    }

    @Test
    fun `session transitions to PREPARING then ERROR on invalid config`() = runTest {
        val config = StreamingConfig() // Invalid: no server URL
        val session = createSession(config = config)

        val states = mutableListOf<SessionState>()
        val job = launch {
            session.sessionState.collect { states.add(it) }
        }

        session.start()
        advanceUntilIdle()

        assertTrue(states.contains(SessionState.PREPARING))
        assertTrue(states.contains(SessionState.ERROR))

        job.cancel()
        session.release()
    }

    @Test
    fun `session can be stopped from IDLE`() = runTest {
        val session = createSession()
        session.stop() // Should be no-op
        assertEquals(SessionState.IDLE, session.sessionState.first())
        session.release()
    }

    @Test
    fun `health flow emits initial disconnected state`() = runTest {
        val session = createSession()
        val health = session.health.first()
        assertEquals(ConnectionState.DISCONNECTED, health.connectionState)
        assertEquals(0, health.videoBitrateKbps)
        session.release()
    }

    @Test
    fun `fake clock advances time`() {
        val clock = FakeClock()
        assertEquals(0L, clock.currentTimeMillis())
        clock.advance(1000)
        assertEquals(1000L, clock.currentTimeMillis())
    }

    private fun createSession(
        config: StreamingConfig = StreamingConfig(
            serverUrl = "rtmp://localhost/app",
            streamKey = "testkey",
        ),
        clock: StreamingSession.Clock = fakeClock,
    ): StreamingSession {
        return StreamingSession(
            config = config,
            engineFactory = TestEngineFactory(),
            videoSource = videoChannel!!,
            audioSource = audioChannel!!,
            clock = clock,
        )
    }

    /** Test engine that immediately succeeds connection. */
    private class TestEngineFactory : StreamingEngineFactory {
        override fun create(protocol: StreamingProtocol) = TestEngine()
    }

    private class TestEngine : StreamingEngine {
        override val protocol = StreamingProtocol.RTMP
        override val health = StreamHealth(connectionState = ConnectionState.CONNECTED)
        override val healthFlow = kotlinx.coroutines.flow.MutableStateFlow(StreamHealth(connectionState = ConnectionState.CONNECTED))
        override val isStreaming = true

        override fun start(
            config: StreamingConfig,
            videoSource: kotlinx.coroutines.channels.ReceiveChannel<EncodedFrame>,
            audioSource: kotlinx.coroutines.channels.ReceiveChannel<EncodedFrame>,
        ): kotlinx.coroutines.flow.StateFlow<StreamHealth> {
            return kotlinx.coroutines.flow.MutableStateFlow(StreamHealth(connectionState = ConnectionState.CONNECTED))
        }

        override suspend fun stop() {}
        override fun sendVideo(frame: EncodedFrame) = true
        override fun sendAudio(frame: EncodedFrame) = true
        override fun requestKeyframe() {}
    }

    /** Controllable clock for testing. */
    private class FakeClock : StreamingSession.Clock {
        private var time = 0L
        fun advance(millis: Long) { time += millis }
        override fun currentTimeMillis() = time
        override fun uptimeMillis() = time
    }
}