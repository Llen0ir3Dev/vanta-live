package com.vanta.live.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.vanta.live.model.Scene
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceProps
import com.vanta.live.model.SourceType
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.parseHexColor
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaBg
import com.vanta.live.ui.theme.VantaGradients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Program preview for a scene.
 *
 * The background is the device-display source. Android does not allow an app to
 * show live display content inside its own window, so the idle preview uses a
 * neutral program canvas; the real display is captured by MediaProjection during
 * recording. Text, color, shape and image layers are rendered here exactly as
 * they are laid out, and the same transforms drive the scene editor.
 */
@Composable
fun StagePreview(
    scene: Scene,
    modifier: Modifier = Modifier,
    selectedSourceId: String? = null,
    interactive: Boolean = false,
    showHandles: Boolean = false,
    onSelect: (String) -> Unit = {},
    onTransform: (
        sourceId: String,
        focusX: Float,
        focusY: Float,
        panX: Float,
        panY: Float,
        zoom: Float,
        rotationDeg: Float,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onResize: (sourceId: String, dragLeft: Boolean, dragTop: Boolean, dx: Float, dy: Float) -> Unit =
        { _, _, _, _, _ -> },
    chrome: Boolean = false,
    /** Stage shape, expressed as width / height. Defaults to the 16:9 program canvas. */
    aspect: Float = 16f / 9f,
    /** Optional ratio badge label, e.g. "9:16". Defaults to the 16:9 stage copy. */
    ratioLabel: String? = null,
    /**
     * Draws a flat, neutral stage instead of the decorative studio gradient. Used
     * by the Scenes/editor preview frames which supply their own charcoal surface.
     */
    flatStage: Boolean = false,
) {
    val colors = Vanta.colors
    val safeAspect = if (aspect.isFinite() && aspect > 0f) aspect else 16f / 9f
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(safeAspect)
            .clip(RoundedCornerShape(14.dp))
            .background(if (flatStage) colors.scenePreview else VantaBg)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp)),
    ) {
        val stageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val compact = maxWidth < 230.dp
        val hasScreen = scene.sources.any { it.type == SourceType.SCREEN }

        Canvas(Modifier.fillMaxSize()) {
            if (!flatStage) {
                drawRect(Brush.linearGradient(VantaGradients.screen))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(colors.accent.copy(alpha = 0.22f), Color.Transparent),
                    ),
                    radius = size.minDimension * 0.85f,
                    center = Offset(size.width * 0.78f, size.height * 0.18f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(colors.cyan.copy(alpha = 0.10f), Color.Transparent),
                    ),
                    radius = size.minDimension * 0.7f,
                    center = Offset(size.width * 0.12f, size.height * 0.9f),
                )
            }
            if (hasScreen) {
                val columns = 16
                val rows = 9
                val lineColor = colors.textPrimary.copy(alpha = 0.05f)
                for (i in 1 until columns) {
                    val x = size.width * i / columns
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                }
                for (j in 1 until rows) {
                    val y = size.height * j / rows
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
            }
        }

        if (hasScreen) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                VantaIcon(
                    glyph = Glyph.SCREEN,
                    modifier = Modifier.size(if (compact) 20.dp else 30.dp),
                    tint = colors.cyan.copy(alpha = 0.55f),
                )
                if (!compact) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "SCREEN CAPTURE",
                        color = colors.cyan.copy(alpha = 0.5f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        text = "Your display is mirrored live during recording",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        scene.sources
            .filterNot { it.type.isCanvas }
            .forEach { source ->
                if (source.visible) {
                    val selected = source.id == selectedSourceId
                    LayerBox(
                        source = source,
                        stageWidthPx = stageWidthPx,
                        stageHeightPx = stageHeightPx,
                        selected = selected,
                        interactive = interactive,
                        showHandles = showHandles && selected,
                        onSelect = onSelect,
                        onTransform = onTransform,
                        onResize = onResize,
                    )
                }
            }

        if (chrome) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "PROGRAM",
                    color = colors.textPrimary.copy(alpha = 0.8f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp,
                )
            }
        }
        if (ratioLabel != null || maxWidth > 420.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = ratioLabel ?: "16:9 • 720P STAGE",
                    color = colors.textSecondary,
                    fontSize = 8.sp,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.LayerBox(
    source: SourceConfig,
    stageWidthPx: Float,
    stageHeightPx: Float,
    selected: Boolean,
    interactive: Boolean,
    showHandles: Boolean,
    onSelect: (String) -> Unit,
    onTransform: (
        String,
        Float,
        Float,
        Float,
        Float,
        Float,
        Float,
    ) -> Unit,
    onResize: (String, Boolean, Boolean, Float, Float) -> Unit,
) {
    val transform = source.transform
    val colors = Vanta.colors
    val widthPx = (transform.width * stageWidthPx).coerceAtLeast(8f)
    val heightPx = (transform.height * stageHeightPx).coerceAtLeast(8f)
    val density = LocalDensity.current

    /** True when the layer's bounding box extends outside the program canvas. */
    val extendsOutsideStage =
        transform.x < -0.01f || transform.y < -0.01f ||
            transform.x + transform.width > 1.01f || transform.y + transform.height > 1.01f

    val gestureModifier = Modifier.pointerInput(source.id, interactive, source.locked) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startPosition = down.position
            onSelect(source.id)
            var moved = false
            var pressed = true
            while (pressed) {
                val event = awaitPointerEvent()
                val pan = event.calculatePan()
                val zoom = event.calculateZoom()
                val rotation = event.calculateRotation()
                if (!moved) {
                    val distance = (event.calculateCentroid() - startPosition).getDistance()
                    if (distance > viewConfiguration.touchSlop || zoom != 1f || rotation != 0f) {
                        moved = true
                    }
                }
                if (moved && interactive && !source.locked) {
                    val centroid = event.calculateCentroid(useCurrent = false)
                    if (centroid != Offset.Unspecified) {
                        onTransform(
                            source.id,
                            (centroid.x / size.width).coerceIn(0f, 1f),
                            (centroid.y / size.height).coerceIn(0f, 1f),
                            pan.x / size.width,
                            pan.y / size.height,
                            zoom,
                            rotation,
                        )
                    }
                    event.changes.forEach { if (it.pressed) it.consume() }
                }
                pressed = event.changes.any { it.pressed }
            }
        }
    }

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (transform.x * stageWidthPx).roundToInt(),
                    (transform.y * stageHeightPx).roundToInt(),
                )
            }
            .size(
                width = with(density) { widthPx.toDp() },
                height = with(density) { heightPx.toDp() },
            )
            .graphicsLayer {
                rotationZ = transform.rotationDeg
                alpha = transform.opacity.coerceIn(0f, 1f)
            }
            .then(gestureModifier)
            .clipToBounds()
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, colors.cyan, RoundedCornerShape(3.dp))
                } else {
                    Modifier
                },
            )
            .then(
                if (extendsOutsideStage && selected) {
                    Modifier.border(2.dp, colors.live, RoundedCornerShape(3.dp))
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .graphicsLayer {
                    val cl = transform.cropLeft.coerceIn(0f, 0.45f)
                    val cr = transform.cropRight.coerceIn(0f, 0.45f)
                    val ct = transform.cropTop.coerceIn(0f, 0.45f)
                    val cb = transform.cropBottom.coerceIn(0f, 0.45f)
                    val sx = 1f / (1f - cl - cr).coerceAtLeast(0.12f)
                    val sy = 1f / (1f - ct - cb).coerceAtLeast(0.12f)
                    scaleX = sx
                    scaleY = sy
                    translationX = -sx * size.width * (cl - 0.5f) - size.width / 2f
                    translationY = -sy * size.height * (ct - 0.5f) - size.height / 2f
                },
        ) {
            SourceContent(
                source = source,
                stageWidthPx = stageWidthPx,
                stageHeightPx = stageHeightPx,
            )
        }

        if (showHandles && !source.locked) {
            ResizeHandle(
                alignment = Alignment.TopStart,
                dragLeft = true,
                dragTop = true,
                stageWidthPx = stageWidthPx,
                stageHeightPx = stageHeightPx,
                sourceId = source.id,
                onResize = onResize,
            )
            ResizeHandle(
                alignment = Alignment.TopEnd,
                dragLeft = false,
                dragTop = true,
                stageWidthPx = stageWidthPx,
                stageHeightPx = stageHeightPx,
                sourceId = source.id,
                onResize = onResize,
            )
            ResizeHandle(
                alignment = Alignment.BottomStart,
                dragLeft = true,
                dragTop = false,
                stageWidthPx = stageWidthPx,
                stageHeightPx = stageHeightPx,
                sourceId = source.id,
                onResize = onResize,
            )
            ResizeHandle(
                alignment = Alignment.BottomEnd,
                dragLeft = false,
                dragTop = false,
                stageWidthPx = stageWidthPx,
                stageHeightPx = stageHeightPx,
                sourceId = source.id,
                onResize = onResize,
            )
        }
    }
}

@Composable
private fun BoxScope.ResizeHandle(
    alignment: Alignment,
    dragLeft: Boolean,
    dragTop: Boolean,
    stageWidthPx: Float,
    stageHeightPx: Float,
    sourceId: String,
    onResize: (String, Boolean, Boolean, Float, Float) -> Unit,
) {
    val xOffset = if (alignment == Alignment.TopStart || alignment == Alignment.BottomStart) {
        (-14).dp
    } else {
        14.dp
    }
    val colors = Vanta.colors
    val yOffset = if (alignment == Alignment.TopStart || alignment == Alignment.TopEnd) {
        (-14).dp
    } else {
        14.dp
    }
    Box(
        modifier = Modifier
            .align(alignment)
            .offset(x = xOffset, y = yOffset)
            .size(28.dp)
            .pointerInput(sourceId, dragLeft, dragTop) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onResize(
                        sourceId,
                        dragLeft,
                        dragTop,
                        dragAmount.x / stageWidthPx,
                        dragAmount.y / stageHeightPx,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(colors.background)
                .border(2.dp, colors.cyan, CircleShape),
        )
    }
}

@Composable
private fun SourceContent(
    source: SourceConfig,
    stageWidthPx: Float,
    stageHeightPx: Float,
) {
    val density = LocalDensity.current
    val colors = Vanta.colors
    when (source.type) {
        SourceType.TEXT -> {
            val background = parseHexColor(
                source.property(SourceProps.BACKGROUND_COLOR, SourceProps.TRANSPARENT),
                Color.Transparent,
            )
            val textColor = parseHexColor(
                source.property(SourceProps.TEXT_COLOR, "#FFFFFFFF"),
                Color.White,
            )
            val fontSizeProp = source.property(SourceProps.FONT_SIZE, "64").toFloatOrNull() ?: 64f
            val fontSize = with(density) {
                (fontSizeProp * stageHeightPx / 720f).coerceAtLeast(4f).toSp()
            }
            val textAlign = when (source.property(SourceProps.TEXT_ALIGN, SourceProps.ALIGN_START)) {
                SourceProps.ALIGN_CENTER -> TextAlign.Center
                SourceProps.ALIGN_END -> TextAlign.End
                else -> TextAlign.Start
            }
            val weight = if (
                source.property(SourceProps.FONT_WEIGHT, SourceProps.WEIGHT_NORMAL) ==
                SourceProps.WEIGHT_BOLD
            ) {
                FontWeight.Bold
            } else {
                FontWeight.Normal
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background),
            ) {
                Text(
                    text = source.property(SourceProps.TEXT, "Text"),
                    color = textColor,
                    fontSize = fontSize,
                    fontWeight = weight,
                    textAlign = textAlign,
                    lineHeight = fontSize * 1.12f,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp),
                )
            }
        }

        SourceType.COLOR -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        parseHexColor(source.property(SourceProps.COLOR, "#FF7C3AED"), colors.accent),
                    ),
            )
        }

        SourceType.SHAPE -> {
            val color = parseHexColor(source.property(SourceProps.COLOR, "#FF22D3EE"), colors.cyan)
            val ellipse = source.property(SourceProps.SHAPE, SourceProps.SHAPE_RECTANGLE) ==
                SourceProps.SHAPE_ELLIPSE
            val radius = (source.property(SourceProps.CORNER_RADIUS, "0").toFloatOrNull() ?: 0f)
                .coerceIn(0f, 0.5f)
            val strokeProp = source.property(SourceProps.STROKE_WIDTH, "0").toFloatOrNull() ?: 0f
            val shape = if (ellipse) {
                CircleShape
            } else {
                RoundedCornerShape(with(density) { (radius * stageHeightPx).toDp() })
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(color)
                    .then(
                        if (strokeProp > 0f) {
                            Modifier.border(
                                width = with(density) { (strokeProp * stageHeightPx / 720f).toDp() },
                                color = colors.textPrimary.copy(alpha = 0.8f),
                                shape = shape,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        SourceType.IMAGE, SourceType.OVERLAY -> {
            val path = source.property(SourceProps.IMAGE_URI)
            val bitmap = rememberSourceBitmap(path)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = source.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PlaceholderLayer(glyph = Glyph.IMAGE, label = "Image")
            }
        }

        SourceType.CAMERA -> PlaceholderLayer(glyph = Glyph.CAMERA, label = "Camera preview")
        SourceType.REMOTE_CAMERA -> PlaceholderLayer(glyph = Glyph.REMOTE, label = "Remote camera")

        else -> PlaceholderLayer(glyph = Glyph.SCREEN, label = source.type.title)
    }
}

@Composable
private fun PlaceholderLayer(glyph: Glyph, label: String) {
    val colors = Vanta.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.accent.copy(alpha = 0.20f))
            .border(1.dp, colors.accentElectric.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            VantaIcon(glyph, Modifier.size(20.dp), Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun rememberSourceBitmap(path: String): ImageBitmap? {
    val state = produceState<ImageBitmap?>(initialValue = null, path) {
        value = if (path.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { decodeScaled(path) }
        }
    }
    return state.value
}

private fun decodeScaled(path: String): ImageBitmap? = runCatching {
    val file = File(path)
    if (!file.exists()) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (
        bounds.outWidth > 0 && bounds.outHeight > 0 &&
        (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600)
    ) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}.getOrNull()
