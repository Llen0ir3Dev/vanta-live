package com.vanta.live.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class VideoPreset(
    val height: Int,
    val frameRate: Int,
    val label: String,
    val defaultBitrateKbps: Int,
) {
    P480_30(480, 30, "480p30", 2000),
    P720_30(720, 30, "720p30", 4000),
    P720_60(720, 60, "720p60", 6000),
    P1080_30(1080, 30, "1080p30", 8000),
    ;

    val description: String
        get() = when (this) {
            P480_30 -> "Light — best for slower phones"
            P720_30 -> "Recommended balance"
            P720_60 -> "Smoother gameplay, more load"
            P1080_30 -> "Sharpest, heaviest"
        }
}

@Serializable
enum class AudioSource(val label: String) {
    NONE("None"),
    MIC("Microphone"),
    INTERNAL("Internal audio"),
    ;

    val description: String
        get() = when (this) {
            NONE -> "Video only"
            MIC -> "Record the phone microphone"
            INTERNAL -> "Capture media audio where Android allows it"
        }
}

@Serializable
data class RecordingSettings(
    val preset: VideoPreset = VideoPreset.P720_30,
    /** 0 means "use the preset default". */
    val videoBitrateKbps: Int = 0,
    val audioSource: AudioSource = AudioSource.MIC,
    val audioBitrateKbps: Int = 128,
    /** Microphone / system-audio gain, 1.0 is unity. */
    val micGain: Float = 1f,
    val lowPowerMode: Boolean = false,
    val keepScreenOn: Boolean = true,
) {
    fun sanitized(): RecordingSettings = copy(
        videoBitrateKbps = if (videoBitrateKbps == 0) 0 else videoBitrateKbps.coerceIn(1000, 30000),
        audioBitrateKbps = audioBitrateKbps.coerceIn(64, 256),
        micGain = if (micGain.isFinite()) micGain.coerceIn(0f, 2f) else 1f,
    )

    fun effectiveBitrateKbps(): Int =
        if (videoBitrateKbps == 0) preset.defaultBitrateKbps else videoBitrateKbps
}

@Serializable
data class StudioProject(
    val schemaVersion: Int = 1,
    val scenes: List<Scene> = emptyList(),
    val activeSceneId: String = "",
    val settings: RecordingSettings = RecordingSettings(),
) {
    val activeScene: Scene?
        get() = scenes.firstOrNull { it.id == activeSceneId } ?: scenes.firstOrNull()

    companion object {
        fun createDefault(): StudioProject {
            val gamingTitle = SourceFactory.create(
                type = SourceType.TEXT,
                id = "src-gaming-title",
                name = "VANTA LIVE",
                properties = mapOf(
                    SourceProps.TEXT to "VANTA LIVE",
                    SourceProps.FONT_SIZE to "72",
                    SourceProps.FONT_WEIGHT to SourceProps.WEIGHT_BOLD,
                    SourceProps.TEXT_COLOR to "#FFFFFFFF",
                    SourceProps.BACKGROUND_COLOR to SourceProps.TRANSPARENT,
                ),
            ).copy(
                transform = SourceTransform(
                    x = 0.04f,
                    y = 0.05f,
                    width = 0.5f,
                    height = 0.14f,
                ),
            )

            val chatText = SourceFactory.create(
                type = SourceType.TEXT,
                id = "src-chat-title",
                name = "Live chat frame",
                properties = mapOf(
                    SourceProps.TEXT to "LIVE CHAT",
                    SourceProps.FONT_SIZE to "40",
                    SourceProps.TEXT_ALIGN to SourceProps.ALIGN_CENTER,
                    SourceProps.TEXT_COLOR to "#FF22D3EE",
                    SourceProps.BACKGROUND_COLOR to "#CC141426",
                ),
            ).copy(
                transform = SourceTransform(
                    x = 0.25f,
                    y = 0.78f,
                    width = 0.5f,
                    height = 0.11f,
                ),
            )

            val brbTitle = SourceFactory.create(
                type = SourceType.TEXT,
                id = "src-brb-title",
                name = "BRB message",
                properties = mapOf(
                    SourceProps.TEXT to "BE RIGHT BACK",
                    SourceProps.FONT_SIZE to "64",
                    SourceProps.TEXT_ALIGN to SourceProps.ALIGN_CENTER,
                    SourceProps.FONT_WEIGHT to SourceProps.WEIGHT_BOLD,
                    SourceProps.TEXT_COLOR to "#FFFFFFFF",
                    SourceProps.BACKGROUND_COLOR to SourceProps.TRANSPARENT,
                ),
            ).copy(
                transform = SourceTransform(
                    x = 0.2f,
                    y = 0.4f,
                    width = 0.6f,
                    height = 0.2f,
                ),
            )

            val gaming = Scene(
                id = "scene-gaming",
                name = "Gaming",
                sources = listOf(SourceFactory.screenCapture("canvas-gaming"), gamingTitle),
            ).normalized()

            val chatting = Scene(
                id = "scene-chatting",
                name = "Just Chatting",
                sources = listOf(SourceFactory.screenCapture("canvas-chatting"), chatText),
            ).normalized()

            val brb = Scene(
                id = "scene-brb",
                name = "BRB",
                sources = listOf(SourceFactory.screenCapture("canvas-brb"), brbTitle),
            ).normalized()

            return StudioProject(
                scenes = listOf(gaming, chatting, brb),
                activeSceneId = gaming.id,
            )
        }
    }
}

/** Generates a stable, unique id. Kept here so all modules create ids the same way. */
fun newId(): String = UUID.randomUUID().toString()
