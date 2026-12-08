package com.vanta.live.recording

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Queries the platform's hardware encoders. Nothing is hard-coded: profiles are
 * only offered when the device's H.264 encoder reports support.
 */
object EncoderCapabilities {

    const val VIDEO_MIME = "video/avc"
    const val AUDIO_MIME = "audio/mp4a-latm"

    private val videoEncoderInfos: List<MediaCodecInfo> by lazy {
        runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(VIDEO_MIME, ignoreCase = true) }
            }
        }.getOrDefault(emptyList())
    }

    private val preferredVideoEncoder: MediaCodecInfo? by lazy {
        videoEncoderInfos.firstOrNull { info ->
            Build.VERSION.SDK_INT < 29 || info.isHardwareAccelerated
        } ?: videoEncoderInfos.firstOrNull()
    }

    fun videoEncoderName(): String? = preferredVideoEncoder?.name

    fun videoEncoderIsHardware(): Boolean =
        preferredVideoEncoder?.let { Build.VERSION.SDK_INT < 29 || it.isHardwareAccelerated } ?: false

    fun isVideoSupported(width: Int, height: Int, frameRate: Int): Boolean {
        if (width <= 0 || height <= 0 || frameRate <= 0) return false
        val info = preferredVideoEncoder ?: return false
        return runCatching {
            val capabilities = info.getCapabilitiesForType(VIDEO_MIME)
            val video = capabilities.videoCapabilities ?: return false
            val supportsSurface = capabilities.colorFormats.contains(
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
            )
            if (!supportsSurface) return false
            video.areSizeAndRateSupported(width, height, frameRate.toDouble())
        }.getOrDefault(false)
    }

    /**
     * Representative probe used to enable/disable a UI profile. The actual
     * capture size is aspect-corrected later by [resolve].
     */
    fun isPresetSupported(height: Int, frameRate: Int): Boolean {
        val width = when {
            height >= 1080 -> 1920
            height >= 720 -> 1280
            else -> 854
        }
        return isVideoSupported(width, height, frameRate)
    }

    fun hasAudioEncoder(): Boolean = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(AUDIO_MIME, ignoreCase = true) }
        }
    }.getOrDefault(false)

    /**
     * Picks the largest aspect-correct size that the encoder accepts for the
     * requested short side. Falls back to 720/480-class sizes, never distorts
     * the aspect ratio, and caps the long side to keep low-end devices happy.
     */
    fun resolve(
        screenWidth: Int,
        screenHeight: Int,
        requestedHeight: Int,
        frameRate: Int,
        bitrateKbps: Int,
    ): ResolvedRecordingSpec? {
        if (screenWidth <= 0 || screenHeight <= 0) return null
        val portrait = screenHeight > screenWidth
        val shortSide = min(screenWidth, screenHeight).toFloat()
        val longSide = max(screenWidth, screenHeight).toFloat()
        val aspect = longSide / shortSide
        val baseCap = when {
            requestedHeight >= 1080 -> 1920
            requestedHeight >= 720 -> 1600
            else -> 1280
        }
        val heights = listOf(requestedHeight, 720, 480, 360)
            .filter { it <= requestedHeight && it > 0 }
            .distinct()
        val caps = listOf(baseCap, 1600, 1280, 960, 854, 640)
            .filter { it > 0 }
            .distinct()

        for (height in heights) {
            for (cap in caps) {
                var encodedLong = (height * aspect).roundToInt().coerceAtMost(cap)
                var encodedShort = (encodedLong / aspect).roundToInt()
                encodedLong = encodedLong and 1.inv()
                encodedShort = encodedShort and 1.inv()
                if (encodedLong < 2 || encodedShort < 2) continue
                val width = if (portrait) encodedShort else encodedLong
                val resolvedHeight = if (portrait) encodedLong else encodedShort
                if (isVideoSupported(width, resolvedHeight, frameRate)) {
                    return ResolvedRecordingSpec(
                        width = width,
                        height = resolvedHeight,
                        frameRate = frameRate,
                        bitrateKbps = bitrateKbps,
                        requestedHeight = requestedHeight,
                    )
                }
            }
        }
        return null
    }

    fun describe(): String {
        val info = preferredVideoEncoder ?: return "No H.264 encoder found"
        val hardware = Build.VERSION.SDK_INT < 29 || info.isHardwareAccelerated
        return "${info.name} (${if (hardware) "hardware" else "software"})"
    }

    fun platformReport(): String = buildString {
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Video encoder: ${describe()}")
        appendLine("Audio encoder available: ${hasAudioEncoder()}")
        append("Profiles: ")
        val names = listOf(480 to 30, 720 to 30, 720 to 60, 1080 to 30)
            .filter { (h, fps) -> isPresetSupported(h, fps) }
            .map { (h, fps) -> "${h}p$fps" }
        append(if (names.isEmpty()) "none detected" else names.joinToString(", "))
    }
}
