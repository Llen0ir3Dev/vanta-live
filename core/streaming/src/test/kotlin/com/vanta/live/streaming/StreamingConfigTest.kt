package com.vanta.live.streaming

import org.junit.Assert.*
import org.junit.Test

class StreamingConfigTest {

    @Test
    fun `sanitized clamps values to valid ranges`() {
        val config = StreamingConfig(
            videoBitrateKbps = 50_000, // too high
            fps = 120, // too high
            width = 1921, // odd
            height = 1081, // odd
            keyframeIntervalSeconds = 20, // too high
            audioBitrateKbps = 500, // too high
            audioSampleRate = 96_000, // too high
            audioChannelCount = 5, // too high
            connectionTimeoutMs = 100, // too low
            socketTimeoutMs = 100, // too low
        ).sanitized()

        assertEquals(20_000, config.videoBitrateKbps)
        assertEquals(60, config.fps)
        assertEquals(1920, config.width)
        assertEquals(1080, config.height)
        assertEquals(10, config.keyframeIntervalSeconds)
        assertEquals(320, config.audioBitrateKbps)
        assertEquals(48_000, config.audioSampleRate)
        assertEquals(2, config.audioChannelCount)
        assertEquals(1_000, config.connectionTimeoutMs)
        assertEquals(1_000, config.socketTimeoutMs)
    }

    @Test
    fun `sanitized ensures even dimensions`() {
        val config = StreamingConfig(width = 1281, height = 721).sanitized()
        assertEquals(1280, config.width)
        assertEquals(720, config.height)
    }

    @Test
    fun `fullRtmpUrl appends stream key correctly`() {
        assertEquals("rtmp://example.com/app/key", StreamingConfig(serverUrl = "rtmp://example.com/app", streamKey = "key").fullRtmpUrl())
        assertEquals("rtmp://example.com/app/key", StreamingConfig(serverUrl = "rtmp://example.com/app/", streamKey = "key").fullRtmpUrl())
    }

    @Test
    fun `isValid returns false for incomplete config`() {
        assertFalse(StreamingConfig().isValid())
        assertFalse(StreamingConfig(serverUrl = "rtmp://a").isValid())
        assertFalse(StreamingConfig(streamKey = "key").isValid())
        assertFalse(StreamingConfig(serverUrl = "rtmp://a", streamKey = "key", width = 0).isValid())
    }

    @Test
    fun `isValid returns true for complete config`() {
        assertTrue(StreamingConfig(
            serverUrl = "rtmp://example.com/app",
            streamKey = "key123",
            width = 1280,
            height = 720,
            fps = 30,
            videoBitrateKbps = 4000,
        ).isValid())
    }
}