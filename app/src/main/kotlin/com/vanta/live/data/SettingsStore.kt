package com.vanta.live.data

import android.content.Context
import com.vanta.live.auth.StreamAspect
import com.vanta.live.auth.StreamPrivacy
import com.vanta.live.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Non-secret application preferences, persisted in plain shared preferences. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val preferredAspect: StreamAspect = StreamAspect.LANDSCAPE,
    val defaultPrivacy: StreamPrivacy = StreamPrivacy.UNLISTED,
    val keepScreenOn: Boolean = true,
    val lowLatency: Boolean = true,
    val preferredVideoHeight: Int = 1080,
    val preferredFrameRate: Int = 30,
    val preferredAudioKbps: Int = 128,
    val confirmBeforeEnding: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val analyticsConsent: Boolean = true,
)

/**
 * Small synchronous settings store.
 *
 * Preferences are read once at startup and written through immediately, which
 * is sufficient for a handful of scalar values and keeps the app free of an
 * extra data-store dependency.
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = MutableStateFlow(_settings.value.themeMode)

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.update { next }
        prefs.edit()
            .putString(KEY_THEME, next.themeMode.name)
            .putString(KEY_ASPECT, next.preferredAspect.name)
            .putString(KEY_PRIVACY, next.defaultPrivacy.name)
            .putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOn)
            .putBoolean(KEY_LOW_LATENCY, next.lowLatency)
            .putInt(KEY_HEIGHT, next.preferredVideoHeight)
            .putInt(KEY_FPS, next.preferredFrameRate)
            .putInt(KEY_AUDIO, next.preferredAudioKbps)
            .putBoolean(KEY_CONFIRM_END, next.confirmBeforeEnding)
            .putBoolean(KEY_HAPTICS, next.hapticsEnabled)
            .putBoolean(KEY_ANALYTICS, next.analyticsConsent)
            .apply()
    }

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    private fun load(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, null)),
            preferredAspect = runCatching {
                StreamAspect.valueOf(
                    prefs.getString(KEY_ASPECT, null) ?: defaults.preferredAspect.name,
                )
            }.getOrDefault(defaults.preferredAspect),
            defaultPrivacy = runCatching {
                StreamPrivacy.valueOf(
                    prefs.getString(KEY_PRIVACY, null) ?: defaults.defaultPrivacy.name,
                )
            }.getOrDefault(defaults.defaultPrivacy),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, defaults.keepScreenOn),
            lowLatency = prefs.getBoolean(KEY_LOW_LATENCY, defaults.lowLatency),
            preferredVideoHeight = prefs.getInt(KEY_HEIGHT, defaults.preferredVideoHeight),
            preferredFrameRate = prefs.getInt(KEY_FPS, defaults.preferredFrameRate),
            preferredAudioKbps = prefs.getInt(KEY_AUDIO, defaults.preferredAudioKbps),
            confirmBeforeEnding = prefs.getBoolean(KEY_CONFIRM_END, defaults.confirmBeforeEnding),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, defaults.hapticsEnabled),
            analyticsConsent = prefs.getBoolean(KEY_ANALYTICS, defaults.analyticsConsent),
        )
    }

    private companion object {
        const val PREFS_NAME = "vanta_settings_v2"
        const val KEY_THEME = "theme_mode"
        const val KEY_ASPECT = "preferred_aspect"
        const val KEY_PRIVACY = "default_privacy"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_LOW_LATENCY = "low_latency"
        const val KEY_HEIGHT = "video_height"
        const val KEY_FPS = "frame_rate"
        const val KEY_AUDIO = "audio_kbps"
        const val KEY_CONFIRM_END = "confirm_end"
        const val KEY_HAPTICS = "haptics"
        const val KEY_ANALYTICS = "analytics_consent"
    }
}
