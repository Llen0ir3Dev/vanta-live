package com.vanta.live.model

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * The kinds of sources VANTA understands.
 *
 * Only a subset is enabled in the first milestone; the enum is stable so that
 * projects written by later versions remain loadable.
 */
@Serializable
enum class SourceType {
    SCREEN,
    CAMERA,
    REMOTE_CAMERA,
    TEXT,
    IMAGE,
    COLOR,
    SHAPE,
    OVERLAY,
    GIF,
    VIDEO,
    BROWSER,
    AUDIO;

    val title: String
        get() = when (this) {
            SCREEN -> "Device display"
            CAMERA -> "Camera"
            REMOTE_CAMERA -> "Remote camera"
            TEXT -> "Text"
            IMAGE -> "Image"
            COLOR -> "Color"
            SHAPE -> "Shape"
            OVERLAY -> "Overlay"
            GIF -> "GIF"
            VIDEO -> "Video"
            BROWSER -> "Browser"
            AUDIO -> "Audio"
        }

    /** The device display is the fixed canvas of a scene, not a free layer. */
    val isCanvas: Boolean get() = this == SCREEN
}

/**
 * Normalised geometry for a visual layer.
 *
 * [x], [y], [width] and [height] are fractions of the scene canvas. Crop values
 * are fractions of each side, so 0.1 crops ten percent of the source edge.
 */
@Serializable
data class SourceTransform(
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 1f,
    val height: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 0f,
    val cropBottom: Float = 0f,
) {
    fun sanitized(): SourceTransform {
        val safeX = x.safeNumber(0f).coerceIn(-2f, 2f)
        val safeY = y.safeNumber(0f).coerceIn(-2f, 2f)
        val safeW = width.safeNumber(1f).coerceIn(0.02f, 3f)
        val safeH = height.safeNumber(1f).coerceIn(0.02f, 3f)
        val left = cropLeft.safeNumber(0f).coerceIn(0f, 0.45f)
        val right = cropRight.safeNumber(0f).coerceIn(0f, 0.45f - left)
        val top = cropTop.safeNumber(0f).coerceIn(0f, 0.45f)
        val bottom = cropBottom.safeNumber(0f).coerceIn(0f, 0.45f - top)
        var rotation = rotationDeg.safeNumber(0f) % 360f
        if (rotation < 0f) rotation += 360f
        return copy(
            x = safeX,
            y = safeY,
            width = safeW,
            height = safeH,
            rotationDeg = rotation,
            opacity = opacity.safeNumber(1f).coerceIn(0f, 1f),
            cropLeft = left,
            cropTop = top,
            cropRight = right,
            cropBottom = bottom,
        )
    }

    companion object {
        val FullCanvas = SourceTransform()
    }
}

private fun Float.safeNumber(fallback: Float): Float = if (isFinite()) this else fallback

@Serializable
data class SourceConfig(
    val id: String,
    val type: SourceType,
    val name: String,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val transform: SourceTransform = SourceTransform(),
    val properties: Map<String, String> = emptyMap(),
) {
    fun property(key: String, fallback: String = ""): String = properties[key] ?: fallback
}

/** Well-known keys used inside [SourceConfig.properties]. */
object SourceProps {
    const val TEXT = "text"
    const val FONT_SIZE = "fontSize"
    const val TEXT_COLOR = "textColor"
    const val BACKGROUND_COLOR = "backgroundColor"
    const val TEXT_ALIGN = "textAlign"
    const val FONT_WEIGHT = "fontWeight"
    const val COLOR = "color"
    const val SHAPE = "shape"
    const val STROKE_WIDTH = "strokeWidth"
    const val CORNER_RADIUS = "cornerRadius"
    const val IMAGE_URI = "imageUri"
    const val IMAGE_FIT = "imageFit"

    const val ALIGN_START = "start"
    const val ALIGN_CENTER = "center"
    const val ALIGN_END = "end"

    const val WEIGHT_NORMAL = "normal"
    const val WEIGHT_BOLD = "bold"

    const val SHAPE_RECTANGLE = "rectangle"
    const val SHAPE_ELLIPSE = "ellipse"

    const val FIT_FIT = "fit"
    const val FIT_FILL = "fill"

    const val TRANSPARENT = "#00000000"
}

object SourceFactory {

    fun screenCapture(id: String = UUID.randomUUID().toString()): SourceConfig = SourceConfig(
        id = id,
        type = SourceType.SCREEN,
        name = "Device display",
        visible = true,
        locked = true,
        transform = SourceTransform.FullCanvas,
    )

    fun create(
        type: SourceType,
        id: String = UUID.randomUUID().toString(),
        name: String = type.title,
        properties: Map<String, String> = emptyMap(),
    ): SourceConfig {
        val defaults = defaultProperties(type) + properties
        val transform = defaultTransform(type)
        return SourceConfig(
            id = id,
            type = type,
            name = name,
            visible = true,
            locked = type.isCanvas,
            transform = transform,
            properties = defaults,
        )
    }

    fun duplicate(source: SourceConfig, id: String = UUID.randomUUID().toString()): SourceConfig {
        require(!source.type.isCanvas) { "The device canvas cannot be duplicated" }
        return source.copy(id = id, name = "${source.name} copy")
    }

    fun defaultProperties(type: SourceType): Map<String, String> = when (type) {
        SourceType.TEXT -> mapOf(
            SourceProps.TEXT to "Your text",
            SourceProps.FONT_SIZE to "64",
            SourceProps.TEXT_COLOR to "#FFFFFFFF",
            SourceProps.BACKGROUND_COLOR to SourceProps.TRANSPARENT,
            SourceProps.TEXT_ALIGN to SourceProps.ALIGN_START,
            SourceProps.FONT_WEIGHT to SourceProps.WEIGHT_BOLD,
        )

        SourceType.COLOR -> mapOf(SourceProps.COLOR to "#FF7C4DFF")

        SourceType.SHAPE -> mapOf(
            SourceProps.COLOR to "#FF3DE1E8",
            SourceProps.SHAPE to SourceProps.SHAPE_RECTANGLE,
            SourceProps.STROKE_WIDTH to "0",
            SourceProps.CORNER_RADIUS to "0",
        )

        SourceType.IMAGE, SourceType.OVERLAY -> mapOf(SourceProps.IMAGE_FIT to SourceProps.FIT_FIT)

        else -> emptyMap()
    }

    fun defaultTransform(type: SourceType): SourceTransform = when (type) {
        SourceType.SCREEN -> SourceTransform.FullCanvas
        SourceType.CAMERA, SourceType.REMOTE_CAMERA ->
            SourceTransform(x = 0.68f, y = 0.62f, width = 0.28f, height = 0.3f)

        SourceType.TEXT ->
            SourceTransform(x = 0.04f, y = 0.06f, width = 0.5f, height = 0.12f)

        SourceType.COLOR, SourceType.SHAPE ->
            SourceTransform(x = 0.1f, y = 0.1f, width = 0.32f, height = 0.3f)

        SourceType.IMAGE, SourceType.GIF ->
            SourceTransform(x = 0.3f, y = 0.3f, width = 0.4f, height = 0.4f)

        SourceType.OVERLAY ->
            SourceTransform(x = 0.2f, y = 0.2f, width = 0.6f, height = 0.6f)

        else -> SourceTransform()
    }
}

@Serializable
data class Scene(
    val id: String,
    val name: String,
    val sources: List<SourceConfig> = emptyList(),
) {
    /** Puts the fixed device canvas at index 0, removes duplicate ids, repairs data. */
    fun normalized(): Scene {
        val seen = HashSet<String>()
        var canvas: SourceConfig? = null
        val overlays = ArrayList<SourceConfig>(sources.size)
        sources.forEach { source ->
            if (!seen.add(source.id)) return@forEach
            val repaired = source.copy(
                name = source.name.trim().ifBlank { source.type.title },
                transform = source.transform.sanitized(),
            )
            if (source.type == SourceType.SCREEN) {
                if (canvas == null) {
                    canvas = repaired.copy(
                        visible = true,
                        locked = true,
                        transform = SourceTransform.FullCanvas,
                    )
                }
            } else {
                overlays += repaired
            }
        }
        val fixedCanvas = canvas ?: SourceFactory.screenCapture()
        return copy(
            name = name.trim().ifBlank { "Scene" },
            sources = listOf(fixedCanvas) + overlays,
        )
    }

    companion object {
        fun create(name: String, id: String = UUID.randomUUID().toString()): Scene =
            Scene(id = id, name = name, sources = emptyList()).normalized()
    }
}
