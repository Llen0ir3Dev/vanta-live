package com.vanta.live.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.theme.*

/**
 * VANTA CORE Emblem — The official brand mark.
 *
 * A precision 6-segment aperture converging to a central diamond.
 * Represents: camera iris, signal focus, central hub of streaming production.
 *
 * Geometry:
 * - 6 trapezoidal segments at 60° intervals (56° segment, 4° gap)
 * - Alternating Electric Purple (#A855F7) and Cyan (#22D3EE)
 * - Central diamond core in White (#F8FAFC)
 * - Outer radius: 0.48 of canvas, Inner radius: 0.18 of canvas
 */
@Composable
fun VantaMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    showBackground: Boolean = false,
    backgroundColor: Color = VantaNavy,
) {
    androidx.compose.foundation.Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(if (size <= 24.dp) 4.dp else 8.dp))
            .background(if (showBackground) backgroundColor else Color.Transparent)
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = size.minDimension * 0.48f
        val innerRadius = size.minDimension * 0.18f
        val segmentAngle = 56f * (Math.PI / 180f)  // 56°
        val gapAngle = 4f * (Math.PI / 180f)       // 4° gap

        // Draw 6 segments
        repeat(6) { i ->
            val startAngle = (i * 60f - 90f) * (Math.PI / 180f) + gapAngle / 2
            val sweepAngle = segmentAngle
            val color = if (i % 2 == 0) PurpleElectric else Cyan

            drawArc(
                brush = SolidColor(color),
                startAngle = startAngle * 180f / Math.PI,
                sweepAngle = sweepAngle * 180f / Math.PI,
                useCenter = true,
                topLeft = Offset(cx - radius, cy - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = Fill,
            )
        }

        // Central diamond core
        val diamondSize = innerRadius * 1.6f
        val halfD = diamondSize / 2f
        val diamondPath = Path().apply {
            moveTo(cx, cy - halfD)      // Top
            lineTo(cx + halfD, cy)      // Right
            lineTo(cx, cy + halfD)      // Bottom
            lineTo(cx - halfD, cy)      // Left
            close()
        }
        drawPath(diamondPath, CoreWhite, style = Fill)

        // Subtle boundary ring (only at larger sizes)
        if (size >= 24.dp) {
            val ringPaint = Paint().apply {
                style = Stroke
                strokeWidth = 1f
                color = Color.White.copy(alpha = 0.08f)
            }
            drawCircle(Offset(cx, cy), radius, ringPaint)
        }
    }
}

@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    label: String = "LIVE",
) {
    Row(
        modifier = modifier
            .background(PurpleElectric.copy(alpha = 0.12f), RoundedCornerShape(sm))
            .border(1.dp, PurpleElectric.copy(alpha = 0.5f), RoundedCornerShape(sm))
            .padding(horizontal = inline, vertical = xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(Cyan, RoundedCornerShape(xs)),
        )
        Spacer(Modifier.width(xs))
        Text(
            text = label,
            color = Cyan,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
    }
}

@Composable
fun VantaWordmark(
    modifier: Modifier = Modifier,
    markSize: Dp = 30.dp,
    textSize: Int = 18,
    showLive: Boolean = true,
    showSlogan: Boolean = false,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        VantaMark(size = markSize)
        Spacer(Modifier.width(group))
        Column(verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "VANTA",
                    color = TextPrimary,
                    fontSize = textSize.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.6.sp,
                )
                if (showLive) {
                    Spacer(Modifier.width(inline))
                    LiveBadge()
                }
            }
            if (showSlogan) {
                Text(
                    text = "Your stream. Your vision.",
                    color = Cyan.copy(alpha = 0.75f),
                    fontSize = 9.sp,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}