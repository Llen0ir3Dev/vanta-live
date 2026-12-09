package com.vanta.live.streaming

import kotlinx.serialization.Serializable

/**
 * Streaming platform profile with pre-configured server URLs and recommended settings.
 *
 * Profiles are serializable for persistence in DataStore/SharedPreferences.
 */
@Serializable
data class StreamProfile(
    /** Unique identifier for the profile. */
    val id: String,
    /** Display name shown in UI. */
    val name: String,
    /** Platform icon identifier (maps to Glyph enum). */
    val glyph: String,
    /** Server URL template (stream key appended or inserted). */
    val serverUrlTemplate: String,
    /** Example stream key format for hint text. */
    val streamKeyHint: String,
    /** Default video bitrate in kbps. */
    val defaultVideoBitrateKbps: Int = 4000,
    /** Default resolution width. */
    val defaultWidth: Int = 1280,
    /** Default resolution height. */
    val defaultHeight: Int = 720,
    /** Default frame rate. */
    val defaultFps: Int = 30,
    /** Default audio bitrate in kbps. */
    val defaultAudioBitrateKbps: Int = 128,
    /** Whether this profile uses RTMP (vs SRT). */
    val isRtmp: Boolean = true,
    /** Whether TLS is required/enforced. */
    val requiresTls: Boolean = false,
) {
    /** Returns a [StreamingConfig] populated with this profile's defaults. */
    fun toConfig(serverUrl: String = serverUrlTemplate, streamKey: String = ""): StreamingConfig {
        return StreamingConfig(
            serverUrl = serverUrl,
            streamKey = streamKey,
            videoBitrateKbps = defaultVideoBitrateKbps,
            fps = defaultFps,
            width = defaultWidth,
            height = defaultHeight,
            audioBitrateKbps = defaultAudioBitrateKbps,
            useTls = requiresTls,
        ).sanitized()
    }

    /** Builds the full RTMP URL for this profile. */
    fun buildRtmpUrl(streamKey: String): String {
        return if (serverUrlTemplate.endsWith("/")) {
            "$serverUrlTemplate$streamKey"
        } else {
            "$serverUrlTemplate/$streamKey"
        }
    }
}

/**
 * Built-in platform profiles.
 */
object StreamProfiles {

    /** Twitch (rtmp://live.twitch.tv/app) */
    val TWITCH = StreamProfile(
        id = "twitch",
        name = "Twitch",
        glyph = "TWITCH",
        serverUrlTemplate = "rtmps://live.twitch.tv/app",
        streamKeyHint = "live_XXXXXXXXXXXXXXXXXXXXXXXXXXXX",
        defaultVideoBitrateKbps = 6000,
        defaultWidth = 1920,
        defaultHeight = 1080,
        defaultFps = 60,
        defaultAudioBitrateKbps = 160,
        isRtmp = true,
        requiresTls = true,
    )

    /** YouTube (rtmps://a.rtmp.youtube.com/live2) */
    val YOUTUBE = StreamProfile(
        id = "youtube",
        name = "YouTube",
        glyph = "YOUTUBE",
        serverUrlTemplate = "rtmps://a.rtmp.youtube.com/live2",
        streamKeyHint = "xxxx-xxxx-xxxx-xxxx-xxxx",
        defaultVideoBitrateKbps = 5000,
        defaultWidth = 1920,
        defaultHeight = 1080,
        defaultFps = 60,
        defaultAudioBitrateKbps = 160,
        isRtmp = true,
        requiresTls = true,
    )

    /** TikTok (rtmps://live.tiktok.com/live) */
    val TIKTOK = StreamProfile(
        id = "tiktok",
        name = "TikTok",
        glyph = "TIKTOK",
        serverUrlTemplate = "rtmps://live.tiktok.com/live",
        streamKeyHint = "XXXXXXXXXXXXXXXXXXXX",
        defaultVideoBitrateKbps = 4000,
        defaultWidth = 1080,
        defaultHeight = 1920, // Vertical!
        defaultFps = 30,
        defaultAudioBitrateKbps = 128,
        isRtmp = true,
        requiresTls = true,
    )

    /** Custom RTMP endpoint. */
    val CUSTOM_RTMP = StreamProfile(
        id = "custom_rtmp",
        name = "Custom RTMP",
        glyph = "RTMP",
        serverUrlTemplate = "rtmp://your-server.com/app",
        streamKeyHint = "your-stream-key",
        defaultVideoBitrateKbps = 4000,
        defaultWidth = 1280,
        defaultHeight = 720,
        defaultFps = 30,
        defaultAudioBitrateKbps = 128,
        isRtmp = true,
        requiresTls = false,
    )

    /** Custom SRT endpoint. */
    val CUSTOM_SRT = StreamProfile(
        id = "custom_srt",
        name = "Custom SRT",
        glyph = "SRT",
        serverUrlTemplate = "srt://your-server.com:9000",
        streamKeyHint = "streamid=your-stream-key",
        defaultVideoBitrateKbps = 4000,
        defaultWidth = 1280,
        defaultHeight = 720,
        defaultFps = 30,
        defaultAudioBitrateKbps = 128,
        isRtmp = false,
        requiresTls = false,
    )

    /** All built-in profiles in display order. */
    val ALL = listOf(TWITCH, YOUTUBE, TIKTOK, CUSTOM_RTMP, CUSTOM_SRT)

    /** Finds a profile by ID. */
    fun getById(id: String): StreamProfile? = ALL.firstOrNull { it.id == id }

    /** Default profile for first launch. */
    val DEFAULT = TWITCH
}

/**
 * User-facing streaming settings persisted across sessions.
 */
@Serializable
data class StreamSettings(
    /** Currently selected profile ID. */
    val activeProfileId: String = StreamProfiles.DEFAULT.id,
    /** Custom server URL (overrides profile template when using custom profiles). */
    val customServerUrl: String = "",
    /** Stream key for the active profile. */
    val streamKey: String = "",
    /** Video bitrate override (0 = use profile default). */
    val videoBitrateKbps: Int = 0,
    /** Resolution width override (0 = use profile default). */
    val width: Int = 0,
    /** Resolution height override (0 = use profile default). */
    val height: Int = 0,
    /** Frame rate override (0 = use profile default). */
    val fps: Int = 0,
    /** Audio bitrate override (0 = use profile default). */
    val audioBitrateKbps: Int = 0,
    /** Whether to use hardware encoder acceleration. */
    val hardwareAcceleration: Boolean = true,
    /** Connection timeout in milliseconds. */
    val connectionTimeoutMs: Int = 10_000,
    /** Socket read/write timeout in milliseconds. */
    val socketTimeoutMs: Int = 5_000,
    /** Allow self-signed certificates (for testing only). */
    val allowSelfSigned: Boolean = false,
) {
    /** Returns the active profile, falling back to default. */
    val activeProfile: StreamProfile
        get() = StreamProfiles.getById(activeProfileId) ?: StreamProfiles.DEFAULT

    /** Builds a [StreamingConfig] from current settings. */
    fun toStreamingConfig(): StreamingConfig {
        val profile = activeProfile
        val base = if (profile.id.startsWith("custom_")) {
            profile.toConfig(customServerUrl, streamKey)
        } else {
            profile.toConfig(profile.serverUrlTemplate, streamKey)
        }
        return base.copy(
            videoBitrateKbps = if (videoBitrateKbps > 0) videoBitrateKbps else base.videoBitrateKbps,
            fps = if (fps > 0) fps else base.fps,
            width = if (width > 0) width else base.width,
            height = if (height > 0) height else base.height,
            audioBitrateKbps = if (audioBitrateKbps > 0) audioBitrateKbps else base.audioBitrateKbps,
            connectionTimeoutMs = connectionTimeoutMs,
            socketTimeoutMs = socketTimeoutMs,
            allowSelfSigned = allowSelfSigned,
            hardwareAcceleration = hardwareAcceleration,
        ).sanitized()
    }

    /** Validates that required fields are present. */
    fun isValid(): Boolean {
        return streamKey.isNotBlank() && activeProfile.isValid()
    }

    /** Creates a copy with the active profile changed. */
    fun withProfile(profile: StreamProfile): StreamSettings {
        return copy(
            activeProfileId = profile.id,
            customServerUrl = if (profile.id.startsWith("custom_")) customServerUrl else "",
            // Reset overrides when switching profiles
            videoBitrateKbps = 0,
            width = 0,
            height = 0,
            fps = 0,
            audioBitrateKbps = 0,
        )
    }
}