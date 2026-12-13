package com.vanta.live.ui.login

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.vanta.live.ui.theme.Vanta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight, GPU-friendly login backdrop.
 *
 * The background is painted with four soft radial gradients (no blur filters, no
 * bitmap layers) that drift slowly and lean toward the most recent finger
 * position. The pointer itself is observed by [LoginScreen] on its initial pass
 * without consuming events, so the sign-in controls layered above stay fully
 * clickable; [touchPoint] is only read inside the draw scope to avoid
 * recomposing the screen on every finger movement.
 */
@Composable
fun AnimatedLoginBackground(
    touchPoint: State<Offset?>,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors

    val transition = rememberInfiniteTransition(label = "loginBackground")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "drift",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(colors.background, colors.backgroundSecondary),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )

        val dark = colors.dark
        val glowAlpha = if (dark) 0.20f else 0.11f
        val minDim = size.minDimension
        val latestTouch = touchPoint.value

        fun blob(
            baseX: Float,
            baseY: Float,
            radiusFactor: Float,
            color: Color,
            phaseOffset: Float,
            travel: Float,
        ) {
            val angle = phase + phaseOffset
            var cx = size.width * baseX +
                cos(angle.toDouble()).toFloat() * size.width * travel
            var cy = size.height * baseY +
                sin(angle.toDouble()).toFloat() * size.height * travel

            if (latestTouch != null) {
                cx += (latestTouch.x - cx) * 0.20f
                cy += (latestTouch.y - cy) * 0.20f
            }

            val radius = minDim * radiusFactor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = glowAlpha),
                        color.copy(alpha = glowAlpha * 0.35f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
        }

        blob(0.16f, 0.24f, 0.64f, colors.accent, 0.0f, 0.05f)
        blob(0.88f, 0.18f, 0.54f, colors.cyan, 1.7f, 0.045f)
        blob(0.80f, 0.82f, 0.60f, colors.accentElectric, 3.2f, 0.05f)
        blob(0.20f, 0.88f, 0.50f, colors.cyan, 4.5f, 0.04f)
    }
}
