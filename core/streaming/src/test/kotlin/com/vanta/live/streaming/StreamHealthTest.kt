package com.vanta.live.streaming

import org.junit.Assert.*
import org.junit.Test

class StreamHealthTest {

    @Test
    fun `isHealthy returns true for good stream`() {
        val health = StreamHealth(
            videoBitrateKbps = 4000,
            audioBitrateKbps = 128,
            fps = 30,
            droppedFrames = 0,
            totalFramesSent = 9000,
            rttMs = 50,
            bufferHealth = 0.8f,
            connectionState = ConnectionState.CONNECTED,
        )
        assertTrue(health.isHealthy)
    }

    @Test
    fun `isHealthy returns false when disconnected`() {
        val health = StreamHealth(
            connectionState = ConnectionState.DISCONNECTED,
        )
        assertFalse(health.isHealthy)
    }

    @Test
    fun `isHealthy returns false when buffer starving`() {
        val health = StreamHealth(
            connectionState = ConnectionState.CONNECTED,
            fps = 30,
            droppedFrames = 0,
            totalFramesSent = 100,
            bufferHealth = 0.1f,
        )
        assertFalse(health.isHealthy)
    }

    @Test
    fun `isHealthy returns false when fps is zero`() {
        val health = StreamHealth(
            connectionState = ConnectionState.CONNECTED,
            fps = 0,
            bufferHealth = 1f,
        )
        assertFalse(health.isHealthy)
    }

    @Test
    fun `isHealthy returns false when drop rate exceeds 10%`() {
        val health = StreamHealth(
            connectionState = ConnectionState.CONNECTED,
            fps = 30,
            droppedFrames = 200,
            totalFramesSent = 800,
            bufferHealth = 1f,
        )
        // drop rate = 200/1000 = 20% > 10%
        assertFalse(health.isHealthy)
    }

    @Test
    fun `toString contains key metrics`() {
        val health = StreamHealth(
            videoBitrateKbps = 4000,
            audioBitrateKbps = 128,
            fps = 30,
            droppedFrames = 5,
            rttMs = 42,
            bufferHealth = 0.75f,
            connectionState = ConnectionState.CONNECTED,
        )
        val str = health.toString()
        assertTrue(str.contains("4000"))
        assertTrue(str.contains("30"))
        assertTrue(str.contains("42"))
        assertTrue(str.contains("75"))
        assertTrue(str.contains("CONNECTED"))
    }
}