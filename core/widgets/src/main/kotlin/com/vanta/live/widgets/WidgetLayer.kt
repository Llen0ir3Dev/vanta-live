package com.vanta.live.widgets

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawRect
import androidx.compose.ui.graphics.drawscope.drawRoundRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.px
import androidx.compose.ui.unit.dp
import com.vanta.live.model.SourceTransform

/**
 * Composable that hosts a widget at a given position/size/z-index with transform.
 *
 * This is the bridge between the widget runtime and the Compose UI tree.
 * It handles:
 * - Positioning (x, y, width, height in normalized coordinates)
 * - Transform (rotation, scale, anchor)
 * - Z-index layering
 * - Clipping to bounds
 * - Debug visualization (bounds, handles)
 *
 * Usage:
 * ```kotlin
 * WidgetLayer(
 *     instance = widgetInstance,
 *     config = widgetConfig,
 *     canvasSize = IntSize(width, height),
 *     onTransformChange = { newTransform -> updateWidgetTransform(widgetId, newTransform) },
 *     isSelected = selectedWidgetId == widgetId,
 * ) { widgetContent ->
 *     WidgetRuntime.render(widgetInstance, widgetConfig)
 * }
 * ```
 */
@Composable
fun WidgetLayer(
    /** The widget instance to render. */
    instance: WidgetInstance,

    /** Current widget configuration (includes transform). */
    config: WidgetConfig,

    /** Canvas size in pixels for normalized-to-pixel conversion. */
    canvasSize: androidx.compose.ui.unit.IntSize,

    /** Optional callback when transform changes (for editor drag handles). */
    onTransformChange: ((WidgetTransform) -> Unit)? = null,

    /** Whether this widget is selected in the editor (shows handles). */
    isSelected: Boolean = false,

    /** Whether we're in edit mode (shows bounds, allows interaction). */
    isEditMode: Boolean = false,

    /** Z-index for layering (from config). */
    zIndex: Int = config.zIndex,

    /** Content lambda that renders the actual widget. */
    content: @Composable () -> Unit,
) {
    val transform = config.transform
    val pixelRect = transform.toPixelRect(canvasSize.width.toFloat(), canvasSize.height.toFloat())

    // Convert normalized transform to pixel values for Compose
    val x = pixelRect.left
    val y = pixelRect.top
    val width = pixelRect.width()
    val height = pixelRect.height()

    // Matrix for rotation/scale around anchor
    val matrix = remember { Matrix() }
    matrix.reset()
    val anchorX = x + width * transform.anchorX
    val anchorY = y + height * transform.anchorY

    if (transform.rotation != 0f || transform.scaleX != 1f || transform.scaleY != 1f) {
        matrix.preTranslate(-anchorX, -anchorY)
        matrix.preScale(transform.scaleX, transform.scaleY)
        matrix.preRotate(transform.rotation)
        matrix.preTranslate(anchorX, anchorY)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(zIndex.toFloat())
            .graphicsLayer {
                this.transform = matrix
                // Set transform origin to anchor point (normalized 0-1)
                this.transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    transform.anchorX,
                    transform.anchorY,
                )
            }
            .clip(WidgetClipShape(pixelRect, canvasSize))
            .pointerInput(Unit) {
                if (isEditMode) {
                    // Handle drag to move
                    detectDragGestures(
                        onDragStart = { },
                        onDrag = { change, dragAmount ->
                            change.consumeAllChanges()
                            val newX = transform.x + dragAmount.x / canvasSize.width
                            val newY = transform.y + dragAmount.y / canvasSize.height
                            onTransformChange?.invoke(transform.copy(
                                x = newX.coerceIn(0f, 1f - transform.width),
                                y = newY.coerceIn(0f, 1f - transform.height),
                            ))
                        },
                        onDragEnd = { },
                    )
                }
            }
    ) {
        // Widget content
        Box(
            modifier = Modifier
                .size(width.px, height.px)
                .graphicsLayer {
                    // Counter-transform for content so it renders correctly
                    this.transform = matrix.invert()
                }
        ) {
            content()
        }

        // Edit mode overlay: bounds, handles, info
        if (isEditMode) {
            WidgetEditOverlay(
                bounds = pixelRect,
                transform = transform,
                config = config,
                instance = instance,
                isSelected = isSelected,
                onTransformChange = onTransformChange,
                canvasSize = canvasSize,
            )
        }
    }
}

/** Custom clip shape that clips to the widget's pixel rect. */
private class WidgetClipShape(
    private val rect: android.graphics.RectF,
    private val canvasSize: androidx.compose.ui.unit.IntSize,
) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.layout.LayoutDirection,
        layoutDirection: androidx.compose.ui.layout.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        return androidx.compose.ui.graphics.Outline.Rectangle(
            androidx.compose.ui.geometry.Rect(
                left = rect.left,
                top = rect.top,
                right = rect.right,
                bottom = rect.bottom,
            )
        )
    }
}

/**
 * Edit mode overlay showing bounds, resize handles, rotation handle, and widget info.
 */
@Composable
fun WidgetEditOverlay(
    bounds: android.graphics.RectF,
    transform: WidgetTransform,
    config: WidgetConfig,
    instance: WidgetInstance,
    isSelected: Boolean,
    onTransformChange: ((WidgetTransform) -> Unit)?,
    canvasSize: androidx.compose.ui.unit.IntSize,
) {
    val handleSize = 16.dp
    val handleRadius = 8.dp
    val strokeWidth = 2.dp
    val accentColor = androidx.compose.ui.graphics.Color(0xFF22D3EE)
    val backgroundColor = androidx.compose.ui.graphics.Color(0xCC1A1A2E)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Handle interactions for resize/rotate
            },
    ) {
        // Selection border
        if (isSelected) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        this.transform = Matrix().apply {
                            val anchorX = bounds.left + bounds.width() * transform.anchorX
                            val anchorY = bounds.top + bounds.height() * transform.anchorY
                            preTranslate(-anchorX, -anchorY)
                            preRotate(transform.rotation)
                            preTranslate(anchorX, anchorY)
                        }
                    },
            ) {
                val path = androidx.compose.ui.graphics.Path()
                path.addRect(
                    androidx.compose.ui.geometry.Rect(
                        left = bounds.left,
                        top = bounds.top,
                        right = bounds.right,
                        bottom = bounds.bottom,
                    )
                )
                drawPath(
                    path = path,
                    color = accentColor,
                    style = androidx.compose.ui.graphics.Stroke(width = strokeWidth.toPx(), cap = androidx.compose.ui.graphics.Cap.Round),
                )
            }
        }

        // Resize handles (corners and edges)
        if (isSelected) {
            // Top-left
            ResizeHandle(
                x = bounds.left - handleRadius.toPx(),
                y = bounds.top - handleRadius.toPx(),
                handleSize = handleSize,
                color = accentColor,
                backgroundColor = backgroundColor,
                onDrag = { dx, dy ->
                    val newWidth = transform.width - dx / canvasSize.width
                    val newHeight = transform.height - dy / canvasSize.height
                    val newX = transform.x + dx / canvasSize.width
                    val newY = transform.y + dy / canvasSize.height
                    if (newWidth > 0.05f && newHeight > 0.05f) {
                        onTransformChange?.invoke(transform.copy(
                            x = newX.coerceIn(0f, 1f - newWidth),
                            y = newY.coerceIn(0f, 1f - newHeight),
                            width = newWidth.coerceIn(0.05f, 1f - newX),
                            height = newHeight.coerceIn(0.05f, 1f - newY),
                        ))
                    }
                },
            )
            // Top-right
            ResizeHandle(
                x = bounds.right - handleRadius.toPx(),
                y = bounds.top - handleRadius.toPx(),
                handleSize = handleSize,
                color = accentColor,
                backgroundColor = backgroundColor,
                onDrag = { dx, dy ->
                    val newWidth = transform.width + dx / canvasSize.width
                    val newHeight = transform.height - dy / canvasSize.height
                    val newY = transform.y + dy / canvasSize.height
                    if (newWidth > 0.05f && newHeight > 0.05f) {
                        onTransformChange?.invoke(transform.copy(
                            y = newY.coerceIn(0f, 1f - newHeight),
                            width = newWidth.coerceIn(0.05f, 1f - transform.x),
                            height = newHeight.coerceIn(0.05f, 1f - newY),
                        ))
                    }
                },
            )
            // Bottom-left
            ResizeHandle(
                x = bounds.left - handleRadius.toPx(),
                y = bounds.bottom - handleRadius.toPx(),
                handleSize = handleSize,
                color = accentColor,
                backgroundColor = backgroundColor,
                onDrag = { dx, dy ->
                    val newWidth = transform.width - dx / canvasSize.width
                    val newHeight = transform.height + dy / canvasSize.height
                    val newX = transform.x + dx / canvasSize.width
                    if (newWidth > 0.05f && newHeight > 0.05f) {
                        onTransformChange?.invoke(transform.copy(
                            x = newX.coerceIn(0f, 1f - newWidth),
                            width = newWidth.coerceIn(0.05f, 1f - newX),
                            height = newHeight.coerceIn(0.05f, 1f - transform.y),
                        ))
                    }
                },
            )
            // Bottom-right
            ResizeHandle(
                x = bounds.right - handleRadius.toPx(),
                y = bounds.bottom - handleRadius.toPx(),
                handleSize = handleSize,
                color = accentColor,
                backgroundColor = backgroundColor,
                onDrag = { dx, dy ->
                    val newWidth = transform.width + dx / canvasSize.width
                    val newHeight = transform.height + dy / canvasSize.height
                    if (newWidth > 0.05f && newHeight > 0.05f) {
                        onTransformChange?.invoke(transform.copy(
                            width = newWidth.coerceIn(0.05f, 1f - transform.x),
                            height = newHeight.coerceIn(0.05f, 1f - transform.y),
                        ))
                    }
                },
            )

            // Rotation handle (above top-center)
            RotationHandle(
                x = bounds.left + bounds.width() / 2,
                y = bounds.top - 40.dp.toPx(),
                handleSize = handleSize,
                color = accentColor,
                backgroundColor = backgroundColor,
                currentRotation = transform.rotation,
                onDrag = { angleDelta ->
                    onTransformChange?.invoke(transform.copy(
                        rotation = (transform.rotation + angleDelta) % 360f,
                    ))
                },
            )
        }

        // Widget info badge
        if (isSelected) {
            InfoBadge(
                x = bounds.left,
                y = bounds.top - 24.dp.toPx(),
                instance = instance,
                config = config,
            )
        }
    }
}

/** Resize handle for widget corners/edges. */
@Composable
fun ResizeHandle(
    x: Float,
    y: Float,
    handleSize: androidx.compose.ui.unit.Dp,
    color: androidx.compose.ui.graphics.Color,
    backgroundColor: androidx.compose.ui.graphics.Color,
    onDrag: (Float, Float) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(handleSize)
            .graphicsLayer {
                translationX = x
                translationY = y
            }
            .background(backgroundColor, androidx.compose.foundation.shape.CircleShape)
            .border(2.dp, color, androidx.compose.foundation.shape.CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { },
                    onDrag = { change, dragAmount ->
                        change.consumeAllChanges()
                        onDrag(dragAmount.x, dragAmount.y)
                    },
                    onDragEnd = { },
                )
            },
    )
}

/** Rotation handle above widget. */
@Composable
fun RotationHandle(
    x: Float,
    y: Float,
    handleSize: androidx.compose.ui.unit.Dp,
    color: androidx.compose.ui.graphics.Color,
    backgroundColor: androidx.compose.ui.graphics.Color,
    currentRotation: Float,
    onDrag: (Float) -> Unit,
) {
    var startAngle = 0f
    Box(
        modifier = Modifier
            .size(handleSize)
            .graphicsLayer {
                translationX = x - handleSize.toPx() / 2
                translationY = y - handleSize.toPx() / 2
            }
            .background(backgroundColor, androidx.compose.foundation.shape.CircleShape)
            .border(2.dp, color, androidx.compose.foundation.shape.CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { },
                    onDrag = { change, dragAmount ->
                        change.consumeAllChanges()
                        // Calculate angle change based on drag around center
                        val centerX = x
                        val centerY = y + 40.dp.toPx() // approximate widget center
                        val currentX = change.position.x
                        val currentY = change.position.y
                        val angle = kotlin.math.atan2(currentY - centerY, currentX - centerX) * 180 / kotlin.math.PI
                        if (startAngle == 0f) startAngle = angle
                        onDrag(angle - startAngle)
                    },
                    onDragEnd = { startAngle = 0f },
                )
            },
    ) {
        // Rotation icon
        androidx.compose.foundation.Canvas(
            modifier = Modifier.fillMaxSize(),
        ) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
            val radius = size.width / 2 - 4.dp.toPx()
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = center - androidx.compose.ui.geometry.Offset(radius, radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = androidx.compose.ui.graphics.Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.Cap.Round),
            )
            // Arrow head
            val arrowAngle = 180f * kotlin.math.PI / 180
            val arrowX = center.x + radius * kotlin.math.cos(arrowAngle)
            val arrowY = center.y + radius * kotlin.math.sin(arrowAngle)
            val path = androidx.compose.ui.graphics.Path()
            path.moveTo(arrowX, arrowY)
            path.lineTo(arrowX - 6.dp.toPx() * kotlin.math.cos(arrowAngle - 0.5f), arrowY - 6.dp.toPx() * kotlin.math.sin(arrowAngle - 0.5f))
            path.moveTo(arrowX, arrowY)
            path.lineTo(arrowX - 6.dp.toPx() * kotlin.math.cos(arrowAngle + 0.5f), arrowY - 6.dp.toPx() * kotlin.math.sin(arrowAngle + 0.5f))
            drawPath(path, color, style = androidx.compose.ui.graphics.Stroke(width = 2.dp.toPx()))
        }
    }
}

/** Info badge showing widget name and type. */
@Composable
fun InfoBadge(
    x: Float,
    y: Float,
    instance: WidgetInstance,
    config: WidgetConfig,
) {
    val name = instance.manifest.name
    val id = instance.instanceId

    Box(
        modifier = Modifier
            .graphicsLayer {
                translationX = x
                translationY = y
            }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .background(Color(0xCC000000), RoundedCornerShape(4.dp))
    ) {
        androidx.compose.material3.Text(
            text = "$name ($id)",
            color = Color.White,
            fontSize = 12.sp,
        )
    }
}

/**
 * Extension to create a Modifier that applies the widget transform.
 * Useful for applying transform in a single modifier chain.
 */
fun Modifier.widgetTransform(
    transform: WidgetTransform,
    canvasSize: androidx.compose.ui.unit.IntSize,
): Modifier {
    val pixelRect = transform.toPixelRect(canvasSize.width.toFloat(), canvasSize.height.toFloat())
    return this
        .size(pixelRect.width().px, pixelRect.height().px)
        .graphicsLayer {
            val anchorX = pixelRect.width() * transform.anchorX
            val anchorY = pixelRect.height() * transform.anchorY
            this.transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                transform.anchorX,
                transform.anchorY,
            )
            if (transform.rotation != 0f) {
                this.rotateZ = transform.rotation
            }
            if (transform.scaleX != 1f || transform.scaleY != 1f) {
                this.scaleX = transform.scaleX
                this.scaleY = transform.scaleY
            }
        }
        .offset(x = pixelRect.left.px, y = pixelRect.top.px)
}

/**
 * Helper to render a widget at a specific z-index with transform.
 * Simplified version for non-editor use (streaming preview, recording).
 */
@Composable
fun WidgetLayerSimple(
    instance: WidgetInstance,
    config: WidgetConfig,
    canvasSize: androidx.compose.ui.unit.IntSize,
    content: @Composable () -> Unit,
) {
    val transform = config.transform
    val pixelRect = transform.toPixelRect(canvasSize.width.toFloat(), canvasSize.height.toFloat())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(config.zIndex.toFloat()),
    ) {
        Box(
            modifier = Modifier
                .size(pixelRect.width().px, pixelRect.height().px)
                .offset(x = pixelRect.left.px, y = pixelRect.top.px)
                .graphicsLayer {
                    this.transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                        transform.anchorX,
                        transform.anchorY,
                    )
                    if (transform.rotation != 0f) {
                        this.rotateZ = transform.rotation
                    }
                    if (transform.scaleX != 1f || transform.scaleY != 1f) {
                        this.scaleX = transform.scaleX
                        this.scaleY = transform.scaleY
                    }
                }
                .clip(WidgetClipShape(pixelRect, canvasSize)),
        ) {
            content()
        }
    }
}