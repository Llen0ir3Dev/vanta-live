package com.vanta.live.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * VANTA Live — Professional Design Tokens
 *
 * Single source of truth for all visual decisions.
 * No inline colors, spacings, or sizes in components.
 */

// ──────────────────────────────────────────────
// Color Tokens
// ──────────────────────────────────────────────

object VantaColors {

    // Core surfaces (dark-first)
    val Background = Color(0xFF070710)
    val BackgroundSecondary = Color(0xFF0D0D1B)
    val BackgroundTertiary = Color(0xFF10101A)

    val Surface = Color(0xFF141426)
    val SurfaceHover = Color(0xFF1A1A2E)
    val SurfaceActive = Color(0xFF1E1E30)
    val SurfaceElevated = Color(0xFF1B1B31)
    val SurfaceOverlay = Color(0xFF1E1E30)

    // Borders
    val Border = Color(0xFF292941)
    val BorderStrong = Color(0xFF3A3A58)
    val BorderSubtle = Color(0xFF1E1E30)

    // Text
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFA1A1B5)
    val TextTertiary = Color(0xFF6E6E85)
    val TextDisabled = Color(0xFF4A4A5E)
    val TextInverse = Color(0xFF070710)

    // Brand (use SPARINGLY)
    val Purple = Color(0xFF7C3AED)
    val PurpleElectric = Color(0xFFA855F7)
    val PurpleDeep = Color(0xFF5B21B6)
    val Cyan = Color(0xFF22D3EE)
    val CyanSoft = Color(0xFF06B6D4)

    // Semantic
    val Live = Color(0xFFFF1744)
    val LiveSoft = Color(0xFFFF4D6A)
    val Success = Color(0xFF10B981)
    val SuccessSoft = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val WarningSoft = Color(0xFFFCD34D)
    val Error = Color(0xFFEF4444)
    val ErrorSoft = Color(0xFFF87171)

    // Opacity helpers
    val OverlayScrim = Color(0x99000000)
    val OverlayLight = Color(0x33FFFFFF)
}

// ──────────────────────────────────────────────
// Typography Scale
// ──────────────────────────────────────────────

object VantaTypography {
    // Display
    val displayLarge = TextToken(32.sp, FontWeight.Bold, -0.5.sp, 40.sp)
    val displayMedium = TextToken(28.sp, FontWeight.Bold, -0.3.sp, 36.sp)
    val displaySmall = TextToken(24.sp, FontWeight.SemiBold, -0.2.sp, 32.sp)

    // Headlines
    val headlineLarge = TextToken(22.sp, FontWeight.SemiBold, -0.1.sp, 28.sp)
    val headlineMedium = TextToken(20.sp, FontWeight.SemiBold, 0.sp, 26.sp)
    val headlineSmall = TextToken(18.sp, FontWeight.SemiBold, 0.sp, 24.sp)

    // Titles
    val titleLarge = TextToken(16.sp, FontWeight.SemiBold, 0.1.sp, 22.sp)
    val titleMedium = TextToken(14.sp, FontWeight.Medium, 0.1.sp, 20.sp)
    val titleSmall = TextToken(13.sp, FontWeight.Medium, 0.2.sp, 18.sp)

    // Body
    val bodyLarge = TextToken(15.sp, FontWeight.Normal, 0.1.sp, 22.sp)
    val bodyMedium = TextToken(13.sp, FontWeight.Normal, 0.2.sp, 19.sp)
    val bodySmall = TextToken(11.sp, FontWeight.Normal, 0.3.sp, 16.sp)

    // Labels
    val labelLarge = TextToken(13.sp, FontWeight.Medium, 0.1.sp, 18.sp)
    val labelMedium = TextToken(11.sp, FontWeight.Medium, 0.3.sp, 15.sp)
    val labelSmall = TextToken(10.sp, FontWeight.Medium, 0.5.sp, 13.sp)

    // Monospace (metrics)
    val monoLarge = TextToken(15.sp, FontWeight.SemiBold, 0.sp, 20.sp, FontFamily.Monospace)
    val monoMedium = TextToken(13.sp, FontWeight.Medium, 0.sp, 18.sp, FontFamily.Monospace)
    val monoSmall = TextToken(11.sp, FontWeight.Medium, 0.sp, 16.sp, FontFamily.Monospace)
    val monoTiny = TextToken(9.sp, FontWeight.Medium, 0.5.sp, 12.sp, FontFamily.Monospace)
}

data class TextToken(
    val size: sp,
    val weight: FontWeight,
    val letterSpacing: sp,
    val lineHeight: sp,
    val fontFamily: FontFamily = FontFamily.SansSerif,
)

// ──────────────────────────────────────────────
// Spacing System (4dp base unit)
// ──────────────────────────────────────────────

object VantaSpacing {
    val none = 0.dp
    val xxxs = 1.dp
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 48.dp

    // Semantic aliases
    val inset = lg
    val insetSm = md
    val inline = sm
    val inlineSm = xs
    val group = md
    val section = lg
    val screen = xl
}

// ──────────────────────────────────────────────
// Radius System
// ──────────────────────────────────────────────

object VantaRadius {
    val none = 0.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    val pill = 999.dp

    // Semantic aliases
    val button = md
    val card = lg
    val chip = pill
    val input = md
    val modal = xl
}

// ──────────────────────────────────────────────
// Elevation / Shadow
// ──────────────────────────────────────────────

object VantaElevation {
    val none = 0.dp
    val low = 1.dp
    val medium = 4.dp
    val high = 8.dp
    val modal = 16.dp
}

// ──────────────────────────────────────────────
// Touch Targets (accessibility)
// ──────────────────────────────────────────────

object VantaTouchTarget {
    val min = 44.dp
    val comfortable = 48.dp
    val generous = 56.dp
}

// ──────────────────────────────────────────────
// Animation
// ──────────────────────────────────────────────

object VantaMotion {
    val instant = 0
    val fast = 100
    val normal = 200
    val slow = 300
    val slower = 400

    val easingStandard = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1.0f)
    val easingDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
    val easingAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)
}