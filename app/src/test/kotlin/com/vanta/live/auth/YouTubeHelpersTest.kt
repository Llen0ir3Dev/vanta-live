package com.vanta.live.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeHelpersTest {

    @Test
    fun parsesIsoDurationsFromYouTube() {
        assertEquals(3_723_000L, parseIsoDurationMs("PT1H2M3S"))
        assertEquals(90_000L, parseIsoDurationMs("PT1M30S"))
        assertEquals(86_400_000L, parseIsoDurationMs("P1D"))
        assertEquals(5_400_000L, parseIsoDurationMs("PT1H30M"))
    }

    @Test
    fun rejectsMissingOrMalformedDurations() {
        assertNull(parseIsoDurationMs(null))
        assertNull(parseIsoDurationMs(""))
        assertNull(parseIsoDurationMs("not-a-duration"))
    }

    @Test
    fun parsesZuluAndOffsetInstants() {
        assertEquals(0L, parseIsoInstantMs("1970-01-01T00:00:00Z"))
        assertEquals(0L, parseIsoInstantMs("1970-01-01T01:00:00+01:00"))
        assertEquals(1000L, parseIsoInstantMs("1970-01-01T00:00:01Z"))
        assertNull(parseIsoInstantMs("yesterday"))
    }

    @Test
    fun computesBroadcastDurationFromInstants() {
        assertEquals(
            90_000L,
            durationBetweenMs(
                "2026-01-01T12:00:00Z",
                "2026-01-01T12:01:30Z",
            ),
        )
        assertNull(durationBetweenMs("2026-01-01T12:00:00Z", null))
        assertEquals(
            0L,
            durationBetweenMs(
                "2026-01-01T12:01:30Z",
                "2026-01-01T12:00:00Z",
            ),
        )
    }

    @Test
    fun mapsLifeCycleStatuses() {
        assertEquals(BroadcastStatus.LIVE, lifeCycleToStatus("live"))
        assertEquals(BroadcastStatus.UPCOMING, lifeCycleToStatus("upcoming"))
        assertEquals(BroadcastStatus.COMPLETE, lifeCycleToStatus("complete"))
        assertEquals(BroadcastStatus.ERROR, lifeCycleToStatus("error"))
        assertEquals(BroadcastStatus.UNKNOWN, lifeCycleToStatus(null))
        assertEquals(BroadcastStatus.UNKNOWN, lifeCycleToStatus("created"))
    }

    @Test
    fun parsesCountsThatYouTubeReturnsAsStrings() {
        assertEquals(1234L, parseCount("1234"))
        assertEquals(1234L, parseCount("1,234"))
        assertNull(parseCount(null))
        assertNull(parseCount(""))
        assertNull(parseCount("hidden"))
    }

    @Test
    fun formatsCountsCompactly() {
        assertEquals("0", compactCount(0L))
        assertEquals("999", compactCount(999L))
        assertEquals("1.5K", compactCount(1_500L))
        assertEquals("2.4M", compactCount(2_400_000L))
        assertEquals("3B", compactCount(3_000_000_000L))
        assertEquals("—", compactCount(null))
    }

    @Test
    fun uses1080pForBothAspects() {
        assertEquals("1080p", resolutionFor(StreamAspect.LANDSCAPE))
        assertEquals("1080p", resolutionFor(StreamAspect.PORTRAIT))
    }
}
