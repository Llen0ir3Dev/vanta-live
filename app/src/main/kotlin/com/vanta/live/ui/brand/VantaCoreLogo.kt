package com.vanta.live.ui.brand

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.theme.*

/**
 * VANTA CORE — Official Brand Identity
 *
 * The VANTA CORE emblem is a precision 6-segment aperture converging to a central diamond.
 * It represents: the camera iris, the signal focus, the central hub of streaming production.
 *
 * Geometry:
 * - 6 trapezoidal segments at 60° intervals
 * - Alternating Electric Purple (#A855F7) and Cyan (#22D3EE)
 * - 1px gap between segments for precision feel
 * - Central diamond core in White (#F8FAFC)
 * - Outer radius: 0.48 of canvas, Inner radius: 0.18 of canvas
 * - Segment angle: 56° (4° gap on each side)
 */

// ──────────────────────────────────────────────
// Color Constants
// ──────────────────────────────────────────────

private val PurpleSeg = Color(0xFFA855F7)  // Electric Purple
private val CyanSeg = Color(0xFF22D3EE)    // Cyan
private val CoreWhite = Color(0xFFF8FAFC)  // White
private val VantaNavy = Color(0xFF070710)  // VANTA Navy
private val VantaDark = Color(0xFF0D0D1B)  // Secondary Dark

// ──────────────────────────────────────────────
// Primary Emblem
// ──────────────────────────────────────────────

@Composable
fun VantaCoreEmblem(
    modifier: Modifier = Modifier.size(120.dp),
    backgroundColor: Color = VantaNavy,
    showBackground: Boolean = true,
    animated: Boolean = false,
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (showBackground) backgroundColor else Color.Transparent)
    ) {
        val size = this.size
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.48f
        val innerRadius = size.minDimension * 0.18f
        val segmentAngle = 56f * (Math.PI / 180f)  // 56°
        val gapAngle = 4f * (Math.PI / 180f)       // 4° gap
        val center = Offset(cx, cy)

        val paint = Paint().apply { style = Fill }

        // Draw 6 segments
        repeat(6) { i ->
            val startAngle = (i * 60f - 90f) * (Math.PI / 180f) + gapAngle / 2
            val sweepAngle = segmentAngle
            val color = if (i % 2 == 0) PurpleSeg else CyanSeg

            paint.color = color
            drawArc(
                brush = SolidColor(color),
                startAngle = startAngle * 180f / Math.PI,
                sweepAngle = sweepAngle * 180f / Math.PI,
                useCenter = true,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2, radius * 2),
                style = Fill,
            )
        }

        // Draw central diamond core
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

        // Optional subtle ring at boundary
        val ringPaint = Paint().apply {
            style = Stroke
            strokeWidth = 1f
            color = Color.White.copy(alpha = 0.08f)
        }
        drawCircle(center, radius, ringPaint)
    }
}

// ──────────────────────────────────────────────
// Wordmark
// ──────────────────────────────────────────────

@Composable
fun VantaWordmark(
    modifier: Modifier = Modifier,
    markSize: Dp = 40.dp,
    textSize: Int = 24,
    showLiveBadge: Boolean = true,
    showSlogan: Boolean = false,
    emblemColor: Color = PurpleSeg,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        VantaCoreEmblem(
            modifier = Modifier.size(markSize),
            showBackground = false,
        )
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "VANTA",
                    color = CoreWhite,
                    fontSize = textSize.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = 2.6.sp,
                )
                if (showLiveBadge) {
                    Spacer(Modifier.width(8.dp))
                    LiveBadge()
                }
            }
            if (showSlogan) {
                Text(
                    text = "Your stream. Your vision.",
                    color = Cyan.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}

// ──────────────────────────────────────────────
// Live Badge
// ──────────────────────────────────────────────

@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    label: String = "LIVE",
) {
    Box(
        modifier = modifier
            .background(PurpleSeg.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .border(1.dp, PurpleSeg.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(Cyan, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = label,
                color = Cyan,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.0.sp,
            )
        }
    }
}

// ──────────────────────────────────────────────
// Android Adaptive Icon
// ──────────────────────────────────────────────

@Composable
fun VantaAdaptiveIconForeground(
    modifier: Modifier = Modifier.size(108.dp),
) {
    // Foreground layer for adaptive icon - emblem only, no background
    val size = 108f
    val cx = size / 2f
    val cy = size / 2f
    val radius = size * 0.36f  // 36% for safe margin (18% each side)
    val innerRadius = size * 0.14f
    val segmentAngle = 56f * (Math.PI / 180f)
    val gapAngle = 4f * (Math.PI / 180f)

    Canvas(modifier = modifier.size(size.dp)) {
        // Segments
        repeat(6) { i ->
            val startAngle = (i * 60f - 90f) * (Math.PI / 180f) + gapAngle / 2
            val sweepAngle = segmentAngle
            val color = if (i % 2 == 0) PurpleSeg else CyanSeg

            drawArc(
                brush = SolidColor(color),
                startAngle = startAngle * 180f / Math.PI,
                sweepAngle = sweepAngle * 180f / Math.PI,
                useCenter = true,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2, radius * 2),
                style = Fill,
            )
        }

        // Core diamond
        val diamondSize = innerRadius * 1.6f
        val halfD = diamondSize / 2f
        val diamondPath = Path().apply {
            moveTo(cx, cy - halfD)
            lineTo(cx + halfD, cy)
            lineTo(cx, cy + halfD)
            lineTo(cx - halfD, cy)
            close()
        }
        drawPath(diamondPath, CoreWhite, style = Fill)
    }
}

@Composable
fun VantaAdaptiveIconBackground(
    modifier: Modifier = Modifier.size(108.dp),
) {
    // Solid background for adaptive icon
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VantaNavy),
    )
}

@Composable
fun VantaAdaptiveIconMonochrome(
    modifier: Modifier = Modifier.size(108.dp),
) {
    // Monochrome version for themed icons
    val size = 108f
    val cx = size / 2f
    val cy = size / 2f
    val radius = size * 0.36f
    val innerRadius = size * 0.14f
    val segmentAngle = 56f * (Math.PI / 180f)
    val gapAngle = 4f * (Math.PI / 180f)

    Canvas(modifier = modifier.size(size.dp)) {
        repeat(6) { i ->
            val startAngle = (i * 60f - 90f) * (Math.PI / 180f) + gapAngle / 2
            val sweepAngle = segmentAngle
            drawArc(
                brush = SolidColor(Color.White),
                startAngle = startAngle * 180f / Math.PI,
                sweepAngle = sweepAngle * 180f / Math.PI,
                useCenter = true,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2, radius * 2),
                style = Fill,
            )
        }
        val diamondSize = innerRadius * 1.6f
        val halfD = diamondSize / 2f
        val diamondPath = Path().apply {
            moveTo(cx, cy - halfD)
            lineTo(cx + halfD, cy)
            lineTo(cx, cy + halfD)
            lineTo(cx - halfD, cy)
            close()
        }
        drawPath(diamondPath, Color.White, style = Fill)
    }
}

// ──────────────────────────────────────────────
// Splash Screen Logo
// ──────────────────────────────────────────────

@Composable
fun VantaSplashLogo(
    modifier: Modifier = Modifier.size(120.dp),
) {
    VantaCoreEmblem(
        modifier = modifier,
        showBackground = false,
    )
}

// ──────────────────────────────────────────────
// Small Size Variants (for notification, status bar)
// ──────────────────────────────────────────────

@Composable
fun VantaCoreEmblemSmall(
    modifier: Modifier = Modifier.size(24.dp),
    tint: Color = CoreWhite,
) {
    // Monochrome tiny version for status bar / notification
    val size = 24f
    val cx = size / 2f
    val cy = size / 2f
    val radius = size * 0.42f
    val innerRadius = size * 0.14f
    val segmentAngle = 56f * (Math.PI / 180f)
    val gapAngle = 4f * (Math.PI / 180f)

    Canvas(modifier = modifier.size(size.dp)) {
        repeat(6) { i ->
            val startAngle = (i * 60f - 90f) * (Math.PI / 180f) + gapAngle / 2
            val sweepAngle = segmentAngle
            drawArc(
                brush = SolidColor(tint),
                startAngle = startAngle * 180f / Math.PI,
                sweepAngle = sweepAngle * 180f / Math.PI,
                useCenter = true,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2, radius * 2),
                style = Fill,
            )
        }
        val diamondSize = innerRadius * 1.6f
        val halfD = diamondSize / 2f
        val diamondPath = Path().apply {
            moveTo(cx, cy - halfD)
            lineTo(cx + halfD, cy)
            lineTo(cx, cy + halfD)
            lineTo(cx - halfD, cy)
            close()
        }
        drawPath(diamondPath, tint, style = Fill)
    }
}

// ──────────────────────────────────────────────
// Branding Board (for presentation)
// ──────────────────────────────────────────────

@Composable
fun VantaBrandingBoard(
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VantaNavy)
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        // Title
        Text(
            text = "VANTA CORE — Brand Identity",
            color = CoreWhite.copy(alpha = 0.5f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.sp,
        )

        // Row 1: Primary Emblem
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Primary Emblem", color = CoreWhite.copy(alpha = 0.6f), fontSize = 12.sp, letterSpacing = 1.sp)
            VantaCoreEmblem(modifier = Modifier.size(160.dp))
        }

        // Row 2: Emblem + Wordmark
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Emblem + Wordmark", color = CoreWhite.copy(alpha = 0.6f), fontSize = 12.sp, letterSpacing = 1.sp)
            VantaWordmark(markSize = 56.dp, textSize = 32, showSlogan = true)
        }

        // Row 3: Android App Icon (square)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Android Adaptive Icon (108×108)", color = CoreWhite.copy(alpha = 0.6f), fontSize = 12.sp, letterSpacing = 1.sp)
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(VantaDark)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
            ) {
                VantaAdaptiveIconForeground(Modifier.size(108.dp))
            }
        }

        // Row 4: Variants
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Variants", color = CoreWhite.copy(alpha = 0.6f), fontSize = 12.sp, letterSpacing = 1.sp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Monochrome
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Monochrome", color = CoreWhite.copy(alpha = 0.5f), fontSize = 10.sp)
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VantaNavy),
                    ) {
                        VantaAdaptiveIconMonochrome(Modifier.size(80.dp))
                    }
                }
                // Dark BG
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Dark Background", color = CoreWhite.copy(alpha = 0.5f), fontSize = 10.sp)
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VantaNavy),
                    ) {
                        VantaCoreEmblem(modifier = Modifier.size(80.dp), showBackground = false)
                    }
                }
                // Light BG
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Light Background", color = CoreWhite.copy(alpha = 0.5f), fontSize = 10.sp)
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White),
                    ) {
                        VantaCoreEmblem(
                            modifier = Modifier.size(80.dp),
                            backgroundColor = Color.White,
                            showBackground = false,
                        )
                    }
                }
            }
        }

        // Row 5: Small Size Legibility
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Small Size Legibility", color = CoreWhite.copy(alpha = 0.6f), fontSize = 12.sp, letterSpacing = 1.sp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("32px", color = CoreWhite.copy(alpha = 0.5f), fontSize = 10.sp)
                    VantaCoreEmblemSmall(Modifier.size(32.dp))
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("24px", color = CoreWhite.copy(alpha = 0.5f), fontSize = 10.sp)
                    VantaCoreEmblemSmall(Modifier.size(24.dp))
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("16px", color = CoreWhite.copy(alpha = 0.5f), fontSize = 10.sp)
                    VantaCoreEmblemSmall(Modifier.size(16.dp))
                }
            }
        }

        // Footer
        Text(
            text = "VANTA Live  •  Professional Mobile Streaming",
            color = CoreWhite.copy(alpha = 0.3f),
            fontSize = 11.sp,
            letterSpacing = 0.5.sp,
        )
    }
}