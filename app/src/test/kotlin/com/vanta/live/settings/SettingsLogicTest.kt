package com.vanta.live.settings

import com.vanta.live.auth.StreamAspect
import com.vanta.live.auth.StreamPrivacy
import com.vanta.live.ui.aspectLabel
import com.vanta.live.ui.channelInitials
import com.vanta.live.ui.clampAudioKbps
import com.vanta.live.ui.clampFrameRate
import com.vanta.live.ui.clampVideoHeight
import com.vanta.live.ui.displayHandle
import com.vanta.live.ui.nearestOption
import com.vanta.live.ui.permissionLabel
import com.vanta.live.ui.privacyLabel
import com.vanta.live.ui.theme.ThemeMode
import com.vanta.live.ui.themeLabel
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure JVM tests for settings parsing, enum mapping and option clamping.
 * Nothing here touches Android, Context or Compose.
 */
class SettingsLogicTest {

    @Test
    fun themeMode_fromKey_isCaseInsensitive() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("LIGHT"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("System"))
    }

    @Test
    fun themeMode_fromKey_fallsBackToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("sepia"))
    }

    @Test
    fun themeMode_labelsCoverEveryEntry() {
        ThemeMode.entries.forEach { mode ->
            val expected = mode.name.lowercase().replaceFirstChar { it.uppercase() }
            assertEquals(expected, themeLabel(mode))
        }
    }

    @Test
    fun streamAspect_labelsMatchRatios() {
        assertEquals("16:9", aspectLabel(StreamAspect.LANDSCAPE))
        assertEquals("9:16", aspectLabel(StreamAspect.PORTRAIT))
        assertEquals(16, StreamAspect.LANDSCAPE.widthRatio)
        assertEquals(9, StreamAspect.PORTRAIT.heightRatio)
    }

    @Test
    fun privacyLabelsCoverEveryEntry() {
        assertEquals("Public", privacyLabel(StreamPrivacy.PUBLIC))
        assertEquals("Unlisted", privacyLabel(StreamPrivacy.UNLISTED))
        assertEquals("Private", privacyLabel(StreamPrivacy.PRIVATE))
    }

    @Test
    fun nearestOption_selectsClosestAndPrefersEarlierTie() {
        assertEquals(720, nearestOption(700, listOf(720, 1080)))
        assertEquals(1080, nearestOption(3000, listOf(720, 1080)))
        // 900 is equidistant: the earliest option wins.
        assertEquals(720, nearestOption(900, listOf(720, 1080)))
        assertEquals(42, nearestOption(42, listOf(42)))
    }

    @Test
    fun clampVideoHeight_onlyReturnsSupportedTargets() {
        assertEquals(720, clampVideoHeight(480))
        assertEquals(720, clampVideoHeight(720))
        assertEquals(1080, clampVideoHeight(1080))
        assertEquals(1080, clampVideoHeight(2160))
        assertEquals(720, clampVideoHeight(0))
    }

    @Test
    fun clampFrameRate_onlyReturnsSupportedTargets() {
        assertEquals(30, clampFrameRate(24))
        assertEquals(30, clampFrameRate(30))
        assertEquals(60, clampFrameRate(59))
        assertEquals(60, clampFrameRate(120))
    }

    @Test
    fun clampAudioKbps_onlyReturnsSupportedTargets() {
        assertEquals(96, clampAudioKbps(64))
        assertEquals(128, clampAudioKbps(140))
        assertEquals(192, clampAudioKbps(320))
    }

    @Test
    fun channelInitials_handlesNamesAndFallback() {
        assertEquals("VL", channelInitials("VANTA Live"))
        assertEquals("V", channelInitials("  vanta  "))
        assertEquals("AB", channelInitials("Alpha Beta Gamma"))
        assertEquals("V", channelInitials(null))
        assertEquals("V", channelInitials("   "))
    }

    @Test
    fun displayHandle_prefixesAtSignOnce() {
        assertEquals("@vanta", displayHandle("vanta"))
        assertEquals("@vanta", displayHandle("  @vanta  "))
        assertEquals("", displayHandle(null))
        assertEquals("", displayHandle(""))
    }

    @Test
    fun permissionLabelsAreHonest() {
        assertEquals("Granted", permissionLabel(true))
        assertEquals("Not granted", permissionLabel(false))
    }
}
