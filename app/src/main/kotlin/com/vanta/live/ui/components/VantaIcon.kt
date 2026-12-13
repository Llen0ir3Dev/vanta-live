package com.vanta.live.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Small, monochrome stroke icon set. Keeping these hand-drawn avoids pulling in
 * the very large material-icons-extended artifact just for a handful of glyphs.
 */
enum class Glyph {
    STUDIO,
    SCENES,
    SOURCES,
    REMOTE,
    RECORDINGS,
    SETTINGS,
    EYE,
    EYE_OFF,
    LOCK,
    UNLOCK,
    DRAG,
    MIC,
    MIC_OFF,
    PAUSE,
    STOP,
    RECORD,
    SCREEN,
    TEXT,
    IMAGE,
    SHAPE,
    COLOR,
    CHEVRON_DOWN,
    CHEVRON_RIGHT,
    CLOSE,
    PLAY,
    CAMERA,
    SIGNAL,
    STORAGE,
    SPEED,
    MEMORY,
    ADD,
    EDIT,
    DELETE,
    LAYERS,
    FULLSCREEN,
    BATTERY,
    WIFI,
    VOLUME,
    LINK,
    QR,
    CHECK,
    ARROW_UP,
    ARROW_DOWN,
    MORE,
    SHARE,
    UNDO,
    REDO,
}

@Composable
fun VantaIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier.size(20.dp),
    tint: Color = LocalContentColor.current,
    strokeWidth: Dp = 1.7.dp,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = size.minDimension
        val stroke = Stroke(
            width = strokeWidth.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val fill = Fill
        fun p(x: Float, y: Float) = Offset(w * x, h * y)

        when (glyph) {
            Glyph.STUDIO -> {
                drawCircle(tint, radius = s * 0.33f, style = stroke)
                val play = Path().apply {
                    moveTo(w * 0.43f, h * 0.35f)
                    lineTo(w * 0.69f, h * 0.5f)
                    lineTo(w * 0.43f, h * 0.65f)
                    close()
                }
                drawPath(play, tint)
            }

            Glyph.SCENES -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.16f, 0.2f),
                    size = Size(w * 0.52f, h * 0.4f),
                    cornerRadius = CornerRadius(s * 0.08f),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.32f, 0.4f),
                    size = Size(w * 0.52f, h * 0.4f),
                    cornerRadius = CornerRadius(s * 0.08f),
                    style = stroke,
                )
            }

            Glyph.SOURCES -> {
                listOf(0.28f, 0.5f, 0.72f).forEach { y ->
                    drawCircle(tint, radius = s * 0.045f, center = p(0.24f, y))
                    drawLine(
                        color = tint,
                        start = p(0.38f, y),
                        end = p(0.8f, y),
                        strokeWidth = strokeWidth.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            Glyph.REMOTE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.32f, 0.12f),
                    size = Size(w * 0.36f, h * 0.76f),
                    cornerRadius = CornerRadius(s * 0.09f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.44f, 0.76f),
                    end = p(0.56f, 0.76f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawArc(
                    color = tint,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = p(0.02f, 0.14f),
                    size = Size(w * 0.28f, h * 0.28f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = p(0.0f, 0.02f),
                    size = Size(w * 0.44f, h * 0.44f),
                    style = stroke,
                )
            }

            Glyph.RECORDINGS -> {
                drawCircle(tint, radius = s * 0.34f, style = stroke)
                drawCircle(tint, radius = s * 0.12f)
            }

            Glyph.SETTINGS -> {
                listOf(0.3f to 0.4f, 0.5f to 0.68f, 0.7f to 0.3f).forEach { (y, knob) ->
                    drawLine(
                        color = tint,
                        start = p(0.2f, y),
                        end = p(0.8f, y),
                        strokeWidth = strokeWidth.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(tint, radius = s * 0.07f, center = p(knob, y), style = stroke)
                }
            }

            Glyph.EYE, Glyph.EYE_OFF -> {
                val eye = Path().apply {
                    moveTo(w * 0.1f, h * 0.5f)
                    cubicTo(w * 0.3f, h * 0.2f, w * 0.7f, h * 0.2f, w * 0.9f, h * 0.5f)
                    cubicTo(w * 0.7f, h * 0.8f, w * 0.3f, h * 0.8f, w * 0.1f, h * 0.5f)
                    close()
                }
                drawPath(eye, tint, style = stroke)
                drawCircle(tint, radius = s * 0.12f)
                if (glyph == Glyph.EYE_OFF) {
                    drawLine(
                        color = tint,
                        start = p(0.18f, 0.16f),
                        end = p(0.82f, 0.84f),
                        strokeWidth = strokeWidth.toPx() + 0.4f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            Glyph.LOCK, Glyph.UNLOCK -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.26f, 0.45f),
                    size = Size(w * 0.48f, h * 0.4f),
                    cornerRadius = CornerRadius(s * 0.08f),
                    style = stroke,
                )
                val shackle = Path().apply {
                    if (glyph == Glyph.LOCK) {
                        moveTo(w * 0.36f, h * 0.45f)
                        lineTo(w * 0.36f, h * 0.33f)
                        cubicTo(w * 0.36f, h * 0.13f, w * 0.64f, h * 0.13f, w * 0.64f, h * 0.33f)
                        lineTo(w * 0.64f, h * 0.45f)
                    } else {
                        moveTo(w * 0.36f, h * 0.45f)
                        lineTo(w * 0.36f, h * 0.3f)
                        cubicTo(w * 0.36f, h * 0.12f, w * 0.66f, h * 0.12f, w * 0.7f, h * 0.28f)
                    }
                }
                drawPath(shackle, tint, style = stroke)
            }

            Glyph.DRAG -> {
                listOf(0.32f, 0.5f, 0.68f).forEach { y ->
                    drawCircle(tint, radius = s * 0.045f, center = p(0.4f, y))
                    drawCircle(tint, radius = s * 0.045f, center = p(0.6f, y))
                }
            }

            Glyph.MIC, Glyph.MIC_OFF -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.4f, 0.12f),
                    size = Size(w * 0.2f, h * 0.38f),
                    cornerRadius = CornerRadius(s * 0.1f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = p(0.28f, 0.32f),
                    size = Size(w * 0.44f, h * 0.3f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.62f),
                    end = p(0.5f, 0.82f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.36f, 0.84f),
                    end = p(0.64f, 0.84f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                if (glyph == Glyph.MIC_OFF) {
                    drawLine(
                        color = tint,
                        start = p(0.16f, 0.14f),
                        end = p(0.84f, 0.86f),
                        strokeWidth = strokeWidth.toPx() + 0.4f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            Glyph.PAUSE -> {
                drawLine(
                    color = tint,
                    start = p(0.38f, 0.25f),
                    end = p(0.38f, 0.75f),
                    strokeWidth = strokeWidth.toPx() * 2.1f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.62f, 0.25f),
                    end = p(0.62f, 0.75f),
                    strokeWidth = strokeWidth.toPx() * 2.1f,
                    cap = StrokeCap.Round,
                )
            }

            Glyph.STOP -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.26f, 0.26f),
                    size = Size(w * 0.48f, h * 0.48f),
                    cornerRadius = CornerRadius(s * 0.08f),
                    style = fill,
                )
            }

            Glyph.RECORD -> drawCircle(tint, radius = s * 0.3f)

            Glyph.SCREEN -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.14f, 0.18f),
                    size = Size(w * 0.72f, h * 0.5f),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.68f),
                    end = p(0.5f, 0.8f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.34f, 0.82f),
                    end = p(0.66f, 0.82f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.TEXT -> {
                drawLine(
                    color = tint,
                    start = p(0.25f, 0.3f),
                    end = p(0.75f, 0.3f),
                    strokeWidth = strokeWidth.toPx() * 1.3f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.3f),
                    end = p(0.5f, 0.76f),
                    strokeWidth = strokeWidth.toPx() * 1.3f,
                    cap = StrokeCap.Round,
                )
            }

            Glyph.IMAGE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.15f, 0.2f),
                    size = Size(w * 0.7f, h * 0.6f),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = stroke,
                )
                drawCircle(tint, radius = s * 0.06f, center = p(0.34f, 0.38f))
                val mountain = Path().apply {
                    moveTo(w * 0.22f, h * 0.7f)
                    lineTo(w * 0.42f, h * 0.5f)
                    lineTo(w * 0.56f, h * 0.63f)
                    lineTo(w * 0.67f, h * 0.55f)
                    lineTo(w * 0.78f, h * 0.7f)
                }
                drawPath(mountain, tint, style = stroke)
            }

            Glyph.SHAPE -> {
                drawCircle(tint, radius = s * 0.2f, center = p(0.58f, 0.42f), style = stroke)
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.2f, 0.5f),
                    size = Size(w * 0.36f, h * 0.3f),
                    cornerRadius = CornerRadius(s * 0.05f),
                    style = stroke,
                )
            }

            Glyph.COLOR -> drawCircle(tint, radius = s * 0.3f)

            Glyph.CHEVRON_DOWN -> {
                drawLine(
                    color = tint,
                    start = p(0.28f, 0.4f),
                    end = p(0.5f, 0.62f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.62f),
                    end = p(0.72f, 0.4f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.CHEVRON_RIGHT -> {
                drawLine(
                    color = tint,
                    start = p(0.4f, 0.28f),
                    end = p(0.62f, 0.5f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.62f, 0.5f),
                    end = p(0.4f, 0.72f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.CLOSE -> {
                drawLine(
                    color = tint,
                    start = p(0.28f, 0.28f),
                    end = p(0.72f, 0.72f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.72f, 0.28f),
                    end = p(0.28f, 0.72f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.PLAY -> {
                val path = Path().apply {
                    moveTo(w * 0.34f, h * 0.22f)
                    lineTo(w * 0.78f, h * 0.5f)
                    lineTo(w * 0.34f, h * 0.78f)
                    close()
                }
                drawPath(path, tint)
            }

            Glyph.CAMERA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.12f, 0.28f),
                    size = Size(w * 0.76f, h * 0.48f),
                    cornerRadius = CornerRadius(s * 0.08f),
                    style = stroke,
                )
                drawCircle(tint, radius = s * 0.13f, center = p(0.5f, 0.52f), style = stroke)
                drawLine(
                    color = tint,
                    start = p(0.36f, 0.28f),
                    end = p(0.42f, 0.18f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.42f, 0.18f),
                    end = p(0.58f, 0.18f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.58f, 0.18f),
                    end = p(0.64f, 0.28f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.SIGNAL -> {
                listOf(0.34f, 0.52f, 0.7f).forEachIndexed { index, x ->
                    val height = 0.2f + index * 0.14f
                    drawLine(
                        color = tint,
                        start = p(x, 0.8f),
                        end = p(x, 0.8f - height),
                        strokeWidth = strokeWidth.toPx() * 1.6f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            Glyph.STORAGE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.16f, 0.2f),
                    size = Size(w * 0.68f, h * 0.6f),
                    cornerRadius = CornerRadius(s * 0.08f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.16f, 0.45f),
                    end = p(0.84f, 0.45f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(tint, radius = s * 0.045f, center = p(0.68f, 0.65f))
            }

            Glyph.SPEED -> {
                drawArc(
                    color = tint,
                    startAngle = 160f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = p(0.14f, 0.2f),
                    size = Size(w * 0.72f, h * 0.72f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.56f),
                    end = p(0.7f, 0.36f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.MEMORY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.24f, 0.24f),
                    size = Size(w * 0.52f, h * 0.52f),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = stroke,
                )
                listOf(0.34f, 0.5f, 0.66f).forEach { x ->
                    drawLine(tint, p(x, 0.1f), p(x, 0.24f), strokeWidth = strokeWidth.toPx())
                    drawLine(tint, p(x, 0.76f), p(x, 0.9f), strokeWidth = strokeWidth.toPx())
                }
                drawLine(tint, p(0.1f, 0.4f), p(0.24f, 0.4f), strokeWidth = strokeWidth.toPx())
                drawLine(tint, p(0.76f, 0.4f), p(0.9f, 0.4f), strokeWidth = strokeWidth.toPx())
            }

            Glyph.ADD -> {
                drawLine(tint, p(0.5f, 0.2f), p(0.5f, 0.8f), strokeWidth = strokeWidth.toPx() * 1.5f)
                drawLine(tint, p(0.2f, 0.5f), p(0.8f, 0.5f), strokeWidth = strokeWidth.toPx() * 1.5f)
            }

            Glyph.EDIT -> {
                drawLine(
                    color = tint,
                    start = p(0.24f, 0.76f),
                    end = p(0.7f, 0.3f),
                    strokeWidth = strokeWidth.toPx() * 1.6f,
                    cap = StrokeCap.Round,
                )
                val tip = Path().apply {
                    moveTo(w * 0.68f, h * 0.22f)
                    lineTo(w * 0.8f, h * 0.34f)
                    lineTo(w * 0.74f, h * 0.4f)
                    lineTo(w * 0.62f, h * 0.28f)
                    close()
                }
                drawPath(tip, tint)
                drawLine(
                    color = tint,
                    start = p(0.2f, 0.8f),
                    end = p(0.34f, 0.8f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.DELETE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.28f, 0.3f),
                    size = Size(w * 0.44f, h * 0.52f),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = stroke,
                )
                drawLine(tint, p(0.2f, 0.28f), p(0.8f, 0.28f), strokeWidth = strokeWidth.toPx())
                drawLine(tint, p(0.42f, 0.18f), p(0.58f, 0.18f), strokeWidth = strokeWidth.toPx())
                drawLine(tint, p(0.42f, 0.42f), p(0.42f, 0.7f), strokeWidth = strokeWidth.toPx())
                drawLine(tint, p(0.58f, 0.42f), p(0.58f, 0.7f), strokeWidth = strokeWidth.toPx())
            }

            Glyph.LAYERS -> {
                val diamond = Path().apply {
                    moveTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.86f, h * 0.38f)
                    lineTo(w * 0.5f, h * 0.62f)
                    lineTo(w * 0.14f, h * 0.38f)
                    close()
                }
                drawPath(diamond, tint, style = stroke)
                val lower = Path().apply {
                    moveTo(w * 0.14f, h * 0.55f)
                    lineTo(w * 0.5f, h * 0.79f)
                    lineTo(w * 0.86f, h * 0.55f)
                }
                drawPath(lower, tint, style = stroke)
            }

            Glyph.FULLSCREEN -> {
                drawLine(tint, p(0.16f, 0.34f), p(0.16f, 0.16f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.16f, 0.16f), p(0.34f, 0.16f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.84f, 0.34f), p(0.84f, 0.16f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.84f, 0.16f), p(0.66f, 0.16f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.16f, 0.66f), p(0.16f, 0.84f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.16f, 0.84f), p(0.34f, 0.84f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.84f, 0.66f), p(0.84f, 0.84f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.84f, 0.84f), p(0.66f, 0.84f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
            }

            Glyph.BATTERY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.1f, 0.32f),
                    size = Size(w * 0.7f, h * 0.36f),
                    cornerRadius = CornerRadius(s * 0.06f),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.82f, 0.4f),
                    size = Size(w * 0.08f, h * 0.2f),
                    cornerRadius = CornerRadius(s * 0.03f),
                    style = fill,
                )
                drawRect(
                    color = tint,
                    topLeft = p(0.16f, 0.4f),
                    size = Size(w * 0.32f, h * 0.2f),
                )
            }

            Glyph.WIFI -> {
                drawArc(
                    color = tint,
                    startAngle = 215f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = p(0.1f, 0.2f),
                    size = Size(w * 0.8f, h * 0.8f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 215f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = p(0.24f, 0.38f),
                    size = Size(w * 0.52f, h * 0.52f),
                    style = stroke,
                )
                drawCircle(tint, radius = s * 0.05f, center = p(0.5f, 0.78f))
            }

            Glyph.VOLUME -> {
                val speaker = Path().apply {
                    moveTo(w * 0.16f, h * 0.4f)
                    lineTo(w * 0.34f, h * 0.4f)
                    lineTo(w * 0.52f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.76f)
                    lineTo(w * 0.34f, h * 0.6f)
                    lineTo(w * 0.16f, h * 0.6f)
                    close()
                }
                drawPath(speaker, tint, style = stroke)
                drawArc(
                    color = tint,
                    startAngle = 300f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = p(0.48f, 0.3f),
                    size = Size(w * 0.28f, h * 0.4f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 300f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = p(0.42f, 0.2f),
                    size = Size(w * 0.46f, h * 0.6f),
                    style = stroke,
                )
            }

            Glyph.LINK -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.12f, 0.42f),
                    size = Size(w * 0.34f, h * 0.22f),
                    cornerRadius = CornerRadius(s * 0.11f),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.54f, 0.36f),
                    size = Size(w * 0.34f, h * 0.22f),
                    cornerRadius = CornerRadius(s * 0.11f),
                    style = stroke,
                )
                drawLine(tint, p(0.38f, 0.52f), p(0.62f, 0.46f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
            }

            Glyph.QR -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.14f, 0.14f),
                    size = Size(w * 0.26f, h * 0.26f),
                    cornerRadius = CornerRadius(s * 0.04f),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.6f, 0.14f),
                    size = Size(w * 0.26f, h * 0.26f),
                    cornerRadius = CornerRadius(s * 0.04f),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = p(0.14f, 0.6f),
                    size = Size(w * 0.26f, h * 0.26f),
                    cornerRadius = CornerRadius(s * 0.04f),
                    style = stroke,
                )
                drawRect(tint, p(0.22f, 0.22f), Size(w * 0.1f, h * 0.1f))
                drawRect(tint, p(0.68f, 0.22f), Size(w * 0.1f, h * 0.1f))
                drawRect(tint, p(0.22f, 0.68f), Size(w * 0.1f, h * 0.1f))
                drawRect(tint, p(0.6f, 0.6f), Size(w * 0.1f, h * 0.1f))
                drawRect(tint, p(0.76f, 0.72f), Size(w * 0.1f, h * 0.1f))
                drawRect(tint, p(0.62f, 0.82f), Size(w * 0.08f, h * 0.06f))
            }

            Glyph.CHECK -> {
                val check = Path().apply {
                    moveTo(w * 0.2f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.74f)
                    lineTo(w * 0.8f, h * 0.28f)
                }
                drawPath(check, tint, style = stroke)
            }

            Glyph.ARROW_UP -> {
                drawLine(tint, p(0.5f, 0.22f), p(0.5f, 0.78f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.3f, 0.42f), p(0.5f, 0.22f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.7f, 0.42f), p(0.5f, 0.22f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
            }

            Glyph.ARROW_DOWN -> {
                drawLine(tint, p(0.5f, 0.22f), p(0.5f, 0.78f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.3f, 0.58f), p(0.5f, 0.78f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.7f, 0.58f), p(0.5f, 0.78f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
            }

            Glyph.MORE -> {
                listOf(0.26f, 0.5f, 0.74f).forEach { x ->
                    drawCircle(tint, radius = s * 0.055f, center = p(x, 0.5f))
                }
            }

            Glyph.SHARE -> {
                drawCircle(tint, radius = s * 0.09f, center = p(0.72f, 0.24f), style = stroke)
                drawCircle(tint, radius = s * 0.09f, center = p(0.72f, 0.76f), style = stroke)
                drawCircle(tint, radius = s * 0.09f, center = p(0.28f, 0.5f), style = stroke)
                drawLine(tint, p(0.36f, 0.46f), p(0.64f, 0.28f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
                drawLine(tint, p(0.36f, 0.54f), p(0.64f, 0.72f), strokeWidth = strokeWidth.toPx(), cap = StrokeCap.Round)
            }

            Glyph.UNDO -> {
                drawArc(
                    color = tint,
                    startAngle = 130f,
                    sweepAngle = 230f,
                    useCenter = false,
                    topLeft = p(0.25f, 0.25f),
                    size = Size(s * 0.5f, s * 0.5f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.35f, 0.42f),
                    end = p(0.5f, 0.55f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.55f),
                    end = p(0.5f, 0.3f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            Glyph.REDO -> {
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 230f,
                    useCenter = false,
                    topLeft = p(0.25f, 0.25f),
                    size = Size(s * 0.5f, s * 0.5f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = p(0.65f, 0.42f),
                    end = p(0.5f, 0.55f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = p(0.5f, 0.55f),
                    end = p(0.5f, 0.3f),
                    strokeWidth = strokeWidth.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
